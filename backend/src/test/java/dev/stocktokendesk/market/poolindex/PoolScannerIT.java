package dev.stocktokendesk.market.poolindex;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import org.apache.ibatis.session.SqlSessionFactory;

import com.mysql.cj.jdbc.MysqlDataSource;
import dev.stocktokendesk.storage.MapperSessions;
import java.io.IOException;
import java.sql.SQLException;
import java.math.BigInteger;
import java.util.List;
import java.util.UUID;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class PoolScannerIT {
    @Test void interruptedForkReplayMatchesCleanScan() throws Exception {
        withSchema(db -> {
            Flyway.configure().dataSource(db).load().migrate();
            exercise(new PoolLedger(db));
        });
    }

    @Test void sharedFactoryKeepsTheWriterLockAcrossPerBlockTransactions() throws Exception {
        withSchema(db -> {
            Flyway.configure().dataSource(db).load().migrate();
            SqlSessionFactory factory = MapperSessions.factory(db);
            IndexedPool pool = IndexedPool.RBLX_USDG_V3;
            PoolLedger ledger = new PoolLedger(factory, pool);
            PoolLedger contender = new PoolLedger(factory, pool);
            ForkFixture fixture = new ForkFixture();
            try (PoolLedger.Session writer = ledger.open(); Connection reader = db.getConnection(); Statement query = reader.createStatement()) {
                writer.append(fixture.header(100), List.of());
                PoolChain.Header next = fixture.header(101);
                PoolChain.Swap swap = fixture.swap(next);
                assertThrows(SQLException.class, () -> writer.append(next, List.of(swap, swap)));
                try (ResultSet rows = query.executeQuery("SELECT height FROM v3_pool_block ORDER BY height")) {
                    assertTrue(rows.next());
                    assertEquals(100L, rows.getLong(1));
                    assertFalse(rows.next());
                }
                SQLException busy = assertThrows(SQLException.class, contender::open);
                assertEquals("Cannot acquire the pool ledger writer lock", busy.getMessage());
                writer.append(next, List.of(swap));
            }
            try (PoolLedger.Session writer = contender.open()) {
                assertEquals(1L, writer.report(100, 101).swapCount());
            }
        });
    }

    @Test void migratingRblxKeepsHistoryAndIsolatesCoverageAndRewinds() throws Exception {
        withSchema(db -> {
            Flyway.configure().dataSource(db).target("2").load().migrate();
            ForkFixture fixture = new ForkFixture();
            PoolChain.Header block = fixture.header(100);
            try (Connection connection = db.getConnection(); Statement sql = connection.createStatement()) {
                sql.execute("INSERT INTO pool_block VALUES (100, '%s', '%s')".formatted(block.hash(), block.parentHash()));
                sql.execute("INSERT INTO pool_swap VALUES (100, 0, '%s', '{}', '9007199254740993', '-2')".formatted(block.hash()));
                sql.execute("UPDATE pool_reconciliation SET pending = TRUE");
            }
            Flyway.configure().dataSource(db).load().migrate();
            IndexedPool second = new IndexedPool(4663, "0x" + "ab".repeat(20));
            try (PoolLedger.Session rblx = new PoolLedger(db).open(); PoolLedger.Session other = new PoolLedger(db, second).open()) {
                assertTrue(rblx.reorgPending());
                assertFalse(other.reorgPending());
                assertNull(other.tip());
                assertNull(other.report(100, 100).swapCount());
                rblx.finishReorg();
                PoolLedger.Report migrated = rblx.report(100, 100);
                assertEquals(1L, migrated.swapCount());
                assertEquals("9007199254740993", migrated.grossAmount0());
                assertEquals(List.of(new PoolLedger.CanonicalSwap(100, block.hash(), block.hash(), 0,
                        "{}", "9007199254740993", "-2")), migrated.swaps());
                other.append(block, List.of(fixture.swap(block)));
                other.append(fixture.header(101), List.of());
                assertEquals(List.of(new PoolLedger.Gap(101, 101)), rblx.report(100, 101).gaps());
                assertEquals(second.address(), other.report(100, 101).pool());
                assertEquals(1L, other.report(100, 101).swapCount());
                assertEquals(0L, other.report(101, 101).swapCount());
                other.beginReorg();
                assertNull(other.report(100, 101).swapCount());
                other.rewind(99);
                other.finishReorg();
                assertNull(other.tip());
                assertEquals(migrated, rblx.report(100, 100));
            }
            try (PoolLedger.Session reopened = new PoolLedger(db).open()) {
                assertEquals("9007199254740993", reopened.report(100, 100).grossAmount0());
            }
        });
    }

    @FunctionalInterface
    private interface SchemaTest {
        void run(MysqlDataSource db) throws Exception;
    }

    private static void withSchema(SchemaTest test) throws Exception {
        String server = System.getenv("CATALOG_TEST_SERVER_URL");
        assertNotNull(server, "Set CATALOG_TEST_SERVER_URL to an isolated MySQL instance");
        MysqlDataSource db = new MysqlDataSource();
        db.setURL(server);
        db.setUser(System.getenv("CATALOG_TEST_USER"));
        db.setPassword(System.getenv("CATALOG_TEST_PASSWORD"));
        String schema = "f05_test_" + UUID.randomUUID().toString().replace("-", "");
        try (Connection admin = db.getConnection(); Statement ddl = admin.createStatement()) {
            ddl.execute("CREATE DATABASE " + schema);
            try {
                db.setURL(server + schema);
                test.run(db);
            } finally {
                ddl.execute("DROP DATABASE " + schema);
            }
        }
    }

    private void exercise(PoolLedger ledger) throws Exception {
        ForkFixture chain = new ForkFixture();
        PoolScanner scanner = new PoolScanner(chain, ledger);
        chain.failure = 102;
        assertThrows(IOException.class, () -> scanner.scan(100, 103));
        try (PoolLedger.Session session = ledger.open()) {
            assertEquals(101, session.tip().height());
            assertNull(session.at(102));
            PoolLedger.Report incomplete = session.report(100, 103);
            assertEquals(List.of(new PoolLedger.Gap(102, 103)), incomplete.gaps());
            assertNull(incomplete.swapCount());
            assertNull(incomplete.grossAmount0());
            assertEquals(0L, session.report(100, 100).swapCount());
        }
        chain.failure = -1;
        scanner.scan(100, 103);
        PoolLedger.Report original;
        try (PoolLedger.Session session = ledger.open()) { original = session.report(100, 103); }
        scanner.scan(100, 103);
        try (PoolLedger.Session session = ledger.open()) { assertEquals(original, session.report(100, 103)); }
        chain.forked = true;
        chain.headerFailure = 102;
        assertThrows(IOException.class, () -> scanner.scan(100, 103));
        try (PoolLedger.Session session = ledger.open()) {
            assertTrue(session.reorgPending());
            assertNull(session.report(100, 103).swapCount());
        }
        chain.headerFailure = -1;
        scanner.scan(100, 103);
        PoolLedger.Report recovered;
        try (PoolLedger.Session session = ledger.open()) {
            recovered = session.report(100, 103);
            assertNotEquals(original, recovered);
            assertEquals(3L, recovered.swapCount());
            assertEquals(BigInteger.ONE.shiftLeft(250).add(BigInteger.ONE).multiply(BigInteger.valueOf(3)).toString(),
                    recovered.grossAmount1());
            session.rewind(99);
        }
        scanner.scan(100, 103);
        try (PoolLedger.Session session = ledger.open()) {
            assertEquals(recovered, session.report(100, 103));
            PoolChain.Header next = chain.header(104);
            PoolChain.Swap swap = chain.swap(next);
            assertThrows(java.sql.SQLException.class, () -> session.append(next, List.of(swap, swap)));
            assertEquals(103, session.tip().height());
            assertNull(session.at(104));
        }
    }

    private static final class ForkFixture implements PoolChain {
        long failure = -1;
        long headerFailure = -1;
        boolean forked;

        private String hash(long height) {
            return "0x%064x".formatted(height + (forked && height >= 101 ? 200 : 0));
        }

        public Header header(long height) throws IOException {
            if (height == headerFailure) throw new IOException("Header unavailable");
            return new Header(height, hash(height), hash(height - 1), height);
        }

        Swap swap(Header header) {
            BigInteger amount = BigInteger.ONE.shiftLeft(250).add(BigInteger.valueOf(forked ? 1 : 0));
            return new Swap(header.hash(), 0, "{}", amount, amount.negate());
        }

        public List<Swap> swaps(Header header) throws IOException {
            if (header.height() == failure) throw new IOException("RPC timeout");
            return header.height() == 100 ? List.of() : List.of(swap(header));
        }
    }
}
