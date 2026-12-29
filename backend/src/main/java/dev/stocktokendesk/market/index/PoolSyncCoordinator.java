package dev.stocktokendesk.market.index;

import dev.stocktokendesk.market.rpc.MarketRpcFields;
import dev.stocktokendesk.market.rpc.MarketRpcMethods;

import com.fasterxml.jackson.databind.JsonNode;
import dev.stocktokendesk.market.activity.PoolActivityQuery;
import dev.stocktokendesk.market.quote.UniswapProtocol;
import dev.stocktokendesk.market.quote.VerifiedRoute;
import dev.stocktokendesk.market.quote.VerifiedRoutes;
import dev.stocktokendesk.market.rpc.MarketRpc;
import java.io.IOException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.concurrent.Executor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class PoolSyncCoordinator {
    private static final Logger LOGGER = LoggerFactory.getLogger(PoolSyncCoordinator.class);
    private static final long NEW_JOB_ID = 0L;
    private static final int INITIAL_ATTEMPT_COUNT = 0;
    private static final long BLOCK_INCREMENT = 1L;
    private static final long BLOCK_RANGE_END_OFFSET = 1L;
    private static final int BLOCK_SEARCH_DIVISOR = 2;
    private static final int BLOCK_NUMBER_MAX_BITS = Long.SIZE - 1;
    private static final int HEX_RADIX = 16;
    private static final String HEX_PREFIX = "0x";
    private final PoolSyncJobRepository jobs;
    private final PoolActivityRepository activity;
    private final MarketRpc rpc;
    private final Executor executor;
    private final Clock clock;
    private static final Instant INCREMENTAL_WINDOW_ANCHOR = Instant.parse("1970-01-02T00:00:00Z");

    private final long cutoffBlock;
    private final long maxBlockRange;

    PoolSyncCoordinator(PoolSyncJobRepository jobs, PoolActivityRepository activity, MarketRpc rpc, Executor executor,
            long maxBlockRange) {
        this(jobs, activity, rpc, executor, maxBlockRange, Clock.systemUTC());
    }

    PoolSyncCoordinator(PoolSyncJobRepository jobs, PoolActivityRepository activity, MarketRpc rpc, Executor executor,
            long maxBlockRange, Clock clock) {
        if (maxBlockRange <= 0) throw new IllegalArgumentException("maxBlockRange must be positive");
        this.jobs = jobs;
        this.activity = activity;
        this.rpc = rpc;
        this.executor = executor;
        this.maxBlockRange = maxBlockRange;
        this.clock = clock;
        this.cutoffBlock = VerifiedRoutes.metadata().cutoffBlock();
    }

    public void ensure(PoolActivityQuery query, List<VerifiedRoute> routes) {
        executor.execute(() -> enqueue(query, routes));
    }

    private static final Duration RECENT_WINDOW = Duration.ofHours(24);

    private void enqueue(PoolActivityQuery query, List<VerifiedRoute> routes) {
        try {
            long head = headBlock();
            Instant now = clock.instant();
            Instant recentWindowEnd = query.endTime().truncatedTo(ChronoUnit.HOURS);
            Instant recentWindowStart = recentWindowEnd.minus(RECENT_WINDOW);
            long recentStart = recentStartBlock(head, recentWindowStart);
            for (VerifiedRoute route : routes) {
                long start = Math.max(firstScannableBlock(), nextBlock(query.chainId(), route));
                while (start <= head) {
                    long end = Math.min(head, start + maxBlockRange - BLOCK_RANGE_END_OFFSET);
                    PoolSyncJobType jobType = start == firstScannableBlock()
                            ? PoolSyncJobType.BACKFILL
                            : PoolSyncJobType.INCREMENTAL;
                    jobs.enqueue(new PoolSyncJob(NEW_JOB_ID, query.chainId(), toProtocol(route.protocol()), route.poolId(),
                            route.stock().address(), settlementTokenIsToken0(route),
                            jobType,
                            INCREMENTAL_WINDOW_ANCHOR, INCREMENTAL_WINDOW_ANCHOR, start, end,
                            PoolSyncJobStatus.PENDING, INITIAL_ATTEMPT_COUNT, now, null, null, null));
                    start = end + BLOCK_INCREMENT;
                }
                enqueueRecent(route, query.chainId(), Math.max(firstScannableBlock(), recentStart), head,
                        recentWindowStart, recentWindowEnd, now);
            }
        } catch (IOException | RuntimeException failure) {
            LOGGER.warn("Pool activity sync enqueue failed for chain {} and token {}: {}", query.chainId(),
                    query.tokenAddress(), failure.getMessage());
            // The page already returned its current data. A later page refresh retries task creation.
        }
    }

    private void enqueueRecent(VerifiedRoute route, int chainId, long start, long head,
            Instant windowStart, Instant windowEnd, Instant now) {
        long current = start;
        while (current <= head) {
            long end = Math.min(head, current + maxBlockRange - BLOCK_RANGE_END_OFFSET);
            jobs.enqueue(new PoolSyncJob(NEW_JOB_ID, chainId, toProtocol(route.protocol()), route.poolId(),
                    route.stock().address(), settlementTokenIsToken0(route),
                    PoolSyncJobType.RECENT, windowStart, windowEnd, current, end,
                    PoolSyncJobStatus.PENDING, INITIAL_ATTEMPT_COUNT, now, null, null, null));
            current = end + BLOCK_INCREMENT;
        }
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
                low = middle + 1;
            } else {
                high = middle;
            }
        }
        return low;
    }

    private Instant blockTimestamp(long blockNumber) throws IOException {
        JsonNode block = rpc.call(MarketRpcMethods.ETH_GET_BLOCK_BY_NUMBER,
                MarketRpc.JSON.createArrayNode().add(MarketRpc.quantity(blockNumber)).add(false));
        return Instant.ofEpochSecond(MarketRpc.quantity(block, MarketRpcFields.BLOCK_TIMESTAMP, BLOCK_NUMBER_MAX_BITS));
    }

    private long nextBlock(int chainId, VerifiedRoute route) {
        List<PoolActivityRepository.PoolCheckpointObservation> checkpoints = activity.findCheckpoints(chainId,
                List.of(route.poolId()));
        long lastScannedBlock = cutoffBlock;
        for (PoolActivityRepository.PoolCheckpointObservation checkpoint : checkpoints) {
            lastScannedBlock = Math.max(lastScannedBlock, checkpoint.lastScannedBlock());
        }
        return lastScannedBlock + BLOCK_INCREMENT;
    }

    private long headBlock() throws IOException {
        String value = rpc.call(MarketRpcMethods.ETH_BLOCK_NUMBER, MarketRpc.JSON.createArrayNode()).asText();
        if (!value.matches(HEX_PREFIX + "(?:0|[1-9a-fA-F][0-9a-fA-F]*)")) throw new IOException("Invalid RPC block number");
        return Long.parseLong(value.substring(HEX_PREFIX.length()), HEX_RADIX);
    }

    private long firstScannableBlock() {
        return cutoffBlock + BLOCK_INCREMENT;
    }

    private static boolean settlementTokenIsToken0(VerifiedRoute route) {
        return route.settlement().address().compareTo(route.stock().address()) < 0;
    }

    private static PoolProtocol toProtocol(UniswapProtocol protocol) {
        return protocol == UniswapProtocol.V3 ? PoolProtocol.V3 : PoolProtocol.V4;
    }
}
