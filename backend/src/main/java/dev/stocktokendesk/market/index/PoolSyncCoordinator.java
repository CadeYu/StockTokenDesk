package dev.stocktokendesk.market.index;

import dev.stocktokendesk.chain.BlockNumberFormat;
import dev.stocktokendesk.market.rpc.MarketRpcFields;
import dev.stocktokendesk.market.rpc.MarketRpcMethods;

import com.fasterxml.jackson.databind.JsonNode;
import dev.stocktokendesk.market.activity.PoolActivityQuery;
import dev.stocktokendesk.market.activity.PoolActivityWindow;
import dev.stocktokendesk.market.quote.VerifiedRoute;
import dev.stocktokendesk.market.quote.VerifiedRoutes;
import dev.stocktokendesk.market.rpc.MarketRpc;
import dev.stocktokendesk.market.rpc.MarketRpcLimits;
import java.io.IOException;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.Executor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class PoolSyncCoordinator {
    private static final Logger LOGGER = LoggerFactory.getLogger(PoolSyncCoordinator.class);
    private static final int BLOCK_SEARCH_DIVISOR = 2;
    private final PoolSyncJobRepository jobs;
    private final PoolActivityRepository activity;
    private final MarketRpc rpc;
    private final Executor executor;
    private final Clock clock;

    private final long cutoffBlock;
    private final long maxBlockRange;
    private final long recentMaxBlockRange;
    private final AtomicBoolean recentEnqueueRunning = new AtomicBoolean();
    private final AtomicBoolean backfillEnqueueRunning = new AtomicBoolean();

    private record ScanContext(int chainId, VerifiedRoute route, Instant createdAt) {
        private PoolSyncJob pendingWithoutActivityWindow(PoolSyncJobType jobType,
                long fromBlock, long toBlock) {
            return pending(jobType, PoolIndexerDefaults.NON_RECENT_WINDOW_ANCHOR,
                    PoolIndexerDefaults.NON_RECENT_WINDOW_ANCHOR, fromBlock, toBlock);
        }

        private PoolSyncJob pendingRecent(Instant windowStart, Instant windowEnd,
                long fromBlock, long toBlock) {
            return pending(PoolSyncJobType.RECENT, windowStart, windowEnd, fromBlock, toBlock);
        }

        private PoolSyncJob pending(PoolSyncJobType jobType, Instant windowStart, Instant windowEnd,
                long fromBlock, long toBlock) {
            return PoolSyncJob.pending(chainId, PoolProtocol.from(route.protocol()), route.poolId(),
                    route.stock().address(), route.settlementTokenIsToken0(), jobType, windowStart, windowEnd,
                    fromBlock, toBlock, createdAt);
        }
    }

    PoolSyncCoordinator(PoolSyncJobRepository jobs, PoolActivityRepository activity, MarketRpc rpc, Executor executor,
            long maxBlockRange) {
        this(jobs, activity, rpc, executor, maxBlockRange, PoolIndexerDefaults.RECENT_MAX_BLOCK_RANGE,
                Clock.systemUTC());
    }

    PoolSyncCoordinator(PoolSyncJobRepository jobs, PoolActivityRepository activity, MarketRpc rpc, Executor executor,
            long maxBlockRange, Clock clock) {
        this(jobs, activity, rpc, executor, maxBlockRange, PoolIndexerDefaults.RECENT_MAX_BLOCK_RANGE, clock);
    }

    PoolSyncCoordinator(PoolSyncJobRepository jobs, PoolActivityRepository activity, MarketRpc rpc, Executor executor,
            long maxBlockRange, long recentMaxBlockRange, Clock clock) {
        if (maxBlockRange < PoolIndexerDefaults.MIN_BLOCK_RANGE
                || recentMaxBlockRange < PoolIndexerDefaults.MIN_BLOCK_RANGE) {
            throw new IllegalArgumentException(PoolSyncMessages.INVALID_MAX_BLOCK_RANGE);
        }
        this.jobs = jobs;
        this.activity = activity;
        this.rpc = rpc;
        this.executor = executor;
        this.maxBlockRange = maxBlockRange;
        this.recentMaxBlockRange = recentMaxBlockRange;
        this.clock = clock;
        this.cutoffBlock = VerifiedRoutes.metadata().cutoffBlock();
    }

    public void ensure(PoolActivityQuery query, List<VerifiedRoute> routes) {
        executor.execute(() -> enqueue(query, routes));
    }

    public void ensureRecent() {
        if (!recentEnqueueRunning.compareAndSet(false, true)) return;
        executor.execute(() -> {
            try {
                Instant windowEnd = PoolActivityWindow.RECENT_ACTIVITY.recentIndexWindowEnd(clock.instant());
                enqueueRecentForAllRoutes(windowEnd);
            } finally {
                recentEnqueueRunning.set(false);
            }
        });
    }

    public void ensureBackfill() {
        if (!backfillEnqueueRunning.compareAndSet(false, true)) return;
        executor.execute(() -> {
            try {
                enqueueNextBackfillForAllRoutes();
            } finally {
                backfillEnqueueRunning.set(false);
            }
        });
    }

    private void enqueueRecentForAllRoutes(Instant windowEnd) {
        try {
            jobs.skipStaleRecent(PoolActivityWindow.RECENT_ACTIVITY.recentIndexWindowStart(windowEnd), clock.instant());
            long head = headBlock();
            PoolActivityWindow recentWindow = PoolActivityWindow.RECENT_ACTIVITY;
            Instant windowStart = recentWindow.recentIndexWindowStart(windowEnd);
            long initialStart = Math.max(firstScannableBlock(), recentStartBlock(head, windowStart));
            for (VerifiedRoute route : VerifiedRoutes.REGISTRY.allRoutes()) {
                PoolProtocol protocol = PoolProtocol.from(route.protocol());
                if (jobs.hasActiveRecent(route.chainId(), protocol, route.poolId())) continue;
                Long checkpoint = jobs.findRecentCheckpoint(route.chainId(), protocol, route.poolId());
                long start = checkpoint == null ? initialStart : BlockNumberFormat.after(checkpoint);
                if (start > head) continue;
                long end = scanRangeEnd(start, head, recentMaxBlockRange);
                ScanContext context = new ScanContext(route.chainId(), route, windowEnd);
                jobs.enqueue(context.pendingRecent(windowStart, windowEnd, start, end));
            }
        } catch (IOException | RuntimeException failure) {
            LOGGER.warn(PoolSyncMessages.ENQUEUE_FAILED, VerifiedRoutes.metadata().cutoffBlock(),
                    "all-routes-recent", failure.getMessage());
            throw new IllegalStateException(PoolSyncMessages.ENQUEUE_FAILED, failure);
        }
    }

    private void enqueueNextBackfillForAllRoutes() {
        try {
            long head = headBlock();
            Instant now = clock.instant();
            for (VerifiedRoute route : VerifiedRoutes.REGISTRY.allRoutes()) {
                long start = Math.max(firstScannableBlock(), nextBlock(route.chainId(), route));
                if (start > head) continue;
                long end = scanRangeEnd(start, head);
                PoolSyncJobType jobType = start == firstScannableBlock()
                        ? PoolSyncJobType.BACKFILL : PoolSyncJobType.INCREMENTAL;
                jobs.enqueue(new ScanContext(route.chainId(), route, now)
                        .pendingWithoutActivityWindow(jobType, start, end));
            }
        } catch (IOException | RuntimeException failure) {
            LOGGER.warn(PoolSyncMessages.ENQUEUE_FAILED, VerifiedRoutes.metadata().cutoffBlock(),
                    "all-routes-backfill", failure.getMessage());
        }
    }

    private void enqueue(PoolActivityQuery query, List<VerifiedRoute> routes) {
        try {
            long head = headBlock();
            Instant now = clock.instant();
            PoolActivityWindow recentWindow = PoolActivityWindow.RECENT_ACTIVITY;
            Instant recentWindowEnd = recentWindow.recentIndexWindowEnd(query.endTime());
            Instant recentWindowStart = recentWindow.recentIndexWindowStart(query.endTime());
            long recentStart = recentStartBlock(head, query.startTime());
            for (VerifiedRoute route : routes) {
                ScanContext context = new ScanContext(query.chainId(), route, now);
                long start = Math.max(firstScannableBlock(), nextBlock(query.chainId(), route));
                while (start <= head) {
                    long end = scanRangeEnd(start, head);
                    PoolSyncJobType jobType = start == firstScannableBlock()
                            ? PoolSyncJobType.BACKFILL
                            : PoolSyncJobType.INCREMENTAL;
                    jobs.enqueue(context.pendingWithoutActivityWindow(jobType, start, end));
                    start = nextScanStart(end);
                }
                enqueueRecent(context, Math.max(firstScannableBlock(), recentStart), head,
                        recentWindowStart, recentWindowEnd);
            }
        } catch (IOException | RuntimeException failure) {
            LOGGER.warn(PoolSyncMessages.ENQUEUE_FAILED, query.chainId(),
                    query.tokenAddress(), failure.getMessage());
            // The page already returned its current data. A later page refresh retries task creation.
        }
    }

    private void enqueueRecent(ScanContext context, long start, long head,
            Instant windowStart, Instant windowEnd) {
        long current = start;
        while (current <= head) {
            long end = scanRangeEnd(current, head, recentMaxBlockRange);
            jobs.enqueue(context.pendingRecent(windowStart, windowEnd, current, end));
            current = nextScanStart(end);
        }
    }

    private long scanRangeEnd(long start, long head) {
        return scanRangeEnd(start, head, maxBlockRange);
    }

    private static long scanRangeEnd(long start, long head, long range) {
        return Math.min(head, start + range - BlockNumberFormat.BLOCK_DISTANCE);
    }

    private long nextScanStart(long rangeEnd) {
        return BlockNumberFormat.after(rangeEnd);
    }

    private long recentStartBlock(long head, Instant target) throws IOException {
        if (head <= cutoffBlock) {
            return firstScannableBlock();
        }
        long low = firstScannableBlock();
        long high = head;
        while (low < high) {
            long middle = low + (high - low) / BLOCK_SEARCH_DIVISOR;
            if (blockTimestamp(middle).isBefore(target)) {
                low = BlockNumberFormat.after(middle);
            } else {
                high = middle;
            }
        }
        return low;
    }

    private Instant blockTimestamp(long blockNumber) throws IOException {
        JsonNode block = rpc.call(MarketRpcMethods.ETH_GET_BLOCK_BY_NUMBER,
                MarketRpc.blockByNumberParams(MarketRpc.quantity(blockNumber)));
        return Instant.ofEpochSecond(MarketRpc.quantity(block, MarketRpcFields.BLOCK_TIMESTAMP, MarketRpcLimits.BLOCK_NUMBER_MAX_BITS));
    }

    private long nextBlock(int chainId, VerifiedRoute route) {
        List<PoolActivityRepository.PoolCheckpointObservation> checkpoints = activity.findCheckpoints(chainId,
                List.of(route.poolId()));
        long lastScannedBlock = cutoffBlock;
        for (PoolActivityRepository.PoolCheckpointObservation checkpoint : checkpoints) {
            lastScannedBlock = Math.max(lastScannedBlock, checkpoint.lastScannedBlock());
        }
        return BlockNumberFormat.after(lastScannedBlock);
    }

    private long headBlock() throws IOException {
        String value = rpc.call(MarketRpcMethods.ETH_BLOCK_NUMBER, MarketRpc.JSON.createArrayNode()).asText();
        return MarketRpc.quantity(value, MarketRpcLimits.BLOCK_NUMBER_MAX_BITS);
    }

    private long firstScannableBlock() {
        return BlockNumberFormat.after(cutoffBlock);
    }

}
