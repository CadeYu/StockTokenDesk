package dev.stocktokendesk.market.poolindex;

import org.apache.ibatis.cursor.Cursor;
import org.apache.ibatis.executor.Executor;
import org.apache.ibatis.session.Configuration;

import dev.stocktokendesk.market.poolindex.PoolChain.Header;
import dev.stocktokendesk.market.poolindex.PoolChain.Swap;
import dev.stocktokendesk.chain.BlockNumberFormat;
import dev.stocktokendesk.chain.UnixTimestampFormat;
import dev.stocktokendesk.storage.MapperSessions;
import java.io.IOException;
import java.math.BigInteger;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Consumer;
import javax.sql.DataSource;
import org.apache.ibatis.exceptions.PersistenceException;
import org.apache.ibatis.session.ExecutorType;
import org.apache.ibatis.session.SqlSessionFactory;
import org.apache.ibatis.session.defaults.DefaultSqlSession;
import org.apache.ibatis.transaction.managed.ManagedTransaction;

public final class PoolLedger {
    private static final int EXPECTED_LOCK_UPDATE_COUNT = 1;
    private final SqlSessionFactory factory;
    private final IndexedPool pool;

    public PoolLedger(DataSource db) {
        this(db, IndexedPool.RBLX_USDG_V3);
    }

    public PoolLedger(DataSource db, IndexedPool pool) {
        this(MapperSessions.factory(db), pool);
    }

    public PoolLedger(SqlSessionFactory factory, IndexedPool pool) {
        this.factory = factory;
        this.pool = pool;
    }

    public enum Status { COMPLETE, PARTIAL }
    public record Gap(long from, long to) {}
    public record CanonicalSwap(long height, String blockHash, String transactionHash, int logIndex,
                                String rawLog, String amount0, String amount1) {}
    public record Report(int chainId, String pool, long from, long to, Status status, List<Gap> gaps,
                         List<CanonicalSwap> swaps, Long swapCount, String grossAmount0, String grossAmount1) {}

    @FunctionalInterface
    private interface MapperCall<T> {
        T run(PoolLedgerMapper mapper) throws SQLException;
    }

    private static void requireLockUpdate(Integer updateCount, String message) throws SQLException {
        if (!Integer.valueOf(EXPECTED_LOCK_UPDATE_COUNT).equals(updateCount)) {
            throw new SQLException(message);
        }
    }

    private <T> T mapped(Connection connection, MapperCall<T> call) throws SQLException {
        Configuration config = factory.getConfiguration();
        // The ledger owns this connection and its transaction across mapper calls.
        Executor executor = config.newExecutor(new ManagedTransaction(connection, false), ExecutorType.BATCH);
        try (DefaultSqlSession session = new DefaultSqlSession(config, executor, false)) {
            T result = call.run(session.getMapper(PoolLedgerMapper.class));
            session.flushStatements();
            return result;
        } catch (PersistenceException failure) {
            throw new SQLException("Pool ledger mapper call failed", failure);
        }
    }

    public Session open() throws SQLException {
        Connection connection = factory.getConfiguration().getEnvironment().getDataSource().getConnection();
        try {
            connection.setAutoCommit(false);
            String lock = mapped(connection, mapper -> {
                String name = mapper.lockName(pool);
                requireLockUpdate(mapper.acquireLock(name), "Cannot acquire the pool ledger writer lock");
                return name;
            });
            return new Session(connection, lock);
        } catch (SQLException | RuntimeException failure) {
            try { connection.close(); } catch (SQLException close) { failure.addSuppressed(close); }
            throw failure;
        }
    }

    public final class Session implements AutoCloseable {
        private final Connection connection;
        private final String lock;

        private Session(Connection connection, String lock) {
            this.connection = connection;
            this.lock = lock;
        }

        public Header tip() throws SQLException {
            return mapped(connection, mapper -> mapper.tip(pool));
        }

        public Header at(long height) throws SQLException {
            return mapped(connection, mapper -> mapper.at(pool, height));
        }

        public void append(Header block, List<Swap> swaps) throws SQLException {
            if (!BlockNumberFormat.isValid(block.height())) {
                throw new IllegalArgumentException("Negative block height");
            }
            if (block.timestamp() == null || !UnixTimestampFormat.isValid(block.timestamp())) {
                throw new IllegalArgumentException("Expected block timestamp");
            }
            Header tip = tip();
            if (tip != null && block.height() <= tip.height()) {
                if (!block.equals(at(block.height()))) throw new SQLException("Conflicting block replay");
                List<CanonicalSwap> stored = committedReport(block.height(), block.height()).swaps();
                List<Swap> orderedSwaps = new ArrayList<>(swaps);
                orderedSwaps.sort(Comparator.comparingInt(Swap::logIndex));
                List<CanonicalSwap> replay = new ArrayList<>();
                for (Swap swap : orderedSwaps) {
                    replay.add(canonical(block, swap));
                }
                if (!stored.equals(replay)) throw new SQLException("Conflicting swap replay");
                return;
            }
            if (tip != null && (PoolBlockBoundaries.before(block.height()) != tip.height()
                    || !tip.hash().equals(block.parentHash()))) {
                throw new SQLException("Block does not extend the committed tip");
            }
            if (tip != null && tip.timestamp() != null && block.timestamp() < tip.timestamp()) {
                throw new SQLException("Block timestamp precedes parent");
            }
            write(mapper -> {
                mapper.insertBlock(pool, block);
                for (Swap swap : swaps) mapper.insertSwap(pool, canonical(block, swap));
            });
        }

        private static CanonicalSwap canonical(Header block, Swap swap) {
            return new CanonicalSwap(block.height(), block.hash(), swap.transactionHash(), swap.logIndex(),
                    swap.rawLog(), swap.amount0().toString(), swap.amount1().toString());
        }

        public void rewind(long keepThrough) throws SQLException {
            write(mapper -> mapper.rewind(pool, keepThrough));
        }

        private void write(Consumer<PoolLedgerMapper> operation) throws SQLException {
            try {
                mapped(connection, mapper -> {
                    operation.accept(mapper);
                    return null;
                });
                connection.commit();
            } catch (SQLException | RuntimeException failure) {
                rollback(failure);
                throw failure;
            }
        }

        private void rollback(Exception failure) throws SQLException {
            try {
                connection.rollback();
            } catch (SQLException broken) {
                failure.addSuppressed(broken);
                connection.abort(Runnable::run);
            }
        }

        public void beginReorg() throws SQLException {
            setReorgPending(true);
        }

        public void finishReorg() throws SQLException {
            setReorgPending(false);
        }

        private void setReorgPending(boolean pending) throws SQLException {
            write(mapper -> mapper.setReorgPending(pool, pending));
        }

        public boolean reorgPending() throws SQLException {
            return Boolean.TRUE.equals(mapped(connection, mapper -> mapper.reorgPending(pool)));
        }

        public Report report(long from, long to) throws SQLException {
            if (!BlockNumberFormat.isValid(from) || from > to) throw new IllegalArgumentException("Invalid block range");
            if (reorgPending()) {
                return new Report(pool.chainId(), pool.address(), from, to, Status.PARTIAL,
                        List.of(new Gap(from, to)), List.of(), null, null, null);
            }
            return committedReport(from, to);
        }

        private Report committedReport(long from, long to) throws SQLException {
            return mapped(connection, mapper -> {
                try (Cursor<PoolLedgerMapper.BlockSwapRow> rows = mapper.reportRows(pool, from, to)) {
                    return summarize(from, to, rows);
                } catch (IOException failure) {
                    throw new SQLException("Cannot close the pool report cursor", failure);
                }
            });
        }

        private Report summarize(long from, long to, Iterable<PoolLedgerMapper.BlockSwapRow> rows) {
            ArrayList<CanonicalSwap> swaps = new ArrayList<CanonicalSwap>();
            ArrayList<Gap> gaps = new ArrayList<Gap>();
            BigInteger gross0 = BigInteger.ZERO, gross1 = BigInteger.ZERO;
            long last = PoolBlockBoundaries.before(from);
            for (PoolLedgerMapper.BlockSwapRow row : rows) {
                long height = row.height();
                if (last < PoolBlockBoundaries.before(height)) {
                    gaps.add(new Gap(PoolBlockBoundaries.after(last), PoolBlockBoundaries.before(height)));
                }
                last = height;
                if (row.transactionHash() == null) continue;
                CanonicalSwap swap = new CanonicalSwap(height, row.blockHash(), row.transactionHash(), row.logIndex(),
                        row.rawLog(), row.amount0(), row.amount1());
                swaps.add(swap);
                gross0 = gross0.add(new BigInteger(swap.amount0()).abs());
                gross1 = gross1.add(new BigInteger(swap.amount1()).abs());
            }
            if (last < to) gaps.add(new Gap(PoolBlockBoundaries.after(last), to));
            boolean complete = gaps.isEmpty();
            return new Report(pool.chainId(), pool.address(), from, to, complete ? Status.COMPLETE : Status.PARTIAL,
                    List.copyOf(gaps), List.copyOf(swaps), complete ? (long) swaps.size() : null,
                    complete ? gross0.toString() : null, complete ? gross1.toString() : null);
        }

        @Override public void close() throws SQLException {
            if (connection.isClosed()) return;
            try (connection) {
                try {
                    connection.rollback();
                    requireLockUpdate(mapped(connection, mapper -> mapper.releaseLock(lock)),
                            "Pool ledger writer lock was lost");
                } catch (SQLException failure) {
                    connection.abort(Runnable::run);
                    throw failure;
                }
            }
        }
    }
}
