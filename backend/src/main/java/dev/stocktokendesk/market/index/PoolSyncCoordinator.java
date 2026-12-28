package dev.stocktokendesk.market.index;

import dev.stocktokendesk.market.activity.PoolActivityQuery;
import dev.stocktokendesk.market.quote.UniswapProtocol;
import dev.stocktokendesk.market.quote.VerifiedRoute;
import dev.stocktokendesk.market.quote.VerifiedRoutes;
import dev.stocktokendesk.market.rpc.MarketRpc;
import java.io.IOException;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.Executor;

public final class PoolSyncCoordinator {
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

    private void enqueue(PoolActivityQuery query, List<VerifiedRoute> routes) {
        try {
            long head = headBlock();
            Instant now = clock.instant();
            for (VerifiedRoute route : routes) {
                long start = Math.max(cutoffBlock + 1, nextBlock(query.chainId(), route));
                while (start <= head) {
                    long end = Math.min(head, start + maxBlockRange - 1);
                    jobs.enqueue(new PoolSyncJob(0, query.chainId(), toProtocol(route.protocol()), route.poolId(),
                            route.stock().address(), route.settlement().address().compareTo(route.stock().address()) < 0,
                            PoolSyncJobType.INCREMENTAL, INCREMENTAL_WINDOW_ANCHOR, INCREMENTAL_WINDOW_ANCHOR, start, end,
                            PoolSyncJobStatus.PENDING, 0, now, null, null, null));
                    start = end + 1;
                }
            }
        } catch (IOException | RuntimeException ignored) {
            // The page already returned its current data. A later page refresh retries task creation.
        }
    }

    private long nextBlock(int chainId, VerifiedRoute route) {
        List<PoolActivityRepository.PoolCheckpointObservation> checkpoints = activity.findCheckpoints(chainId,
                List.of(route.poolId()));
        return checkpoints.stream()
                .mapToLong(PoolActivityRepository.PoolCheckpointObservation::lastScannedBlock)
                .max()
                .orElse(cutoffBlock) + 1;
    }

    private long headBlock() throws IOException {
        String value = rpc.call("eth_blockNumber", MarketRpc.JSON.createArrayNode()).asText();
        if (!value.matches("0x(?:0|[1-9a-fA-F][0-9a-fA-F]*)")) throw new IOException("Invalid RPC block number");
        return Long.parseLong(value.substring(2), 16);
    }

    private static PoolProtocol toProtocol(UniswapProtocol protocol) {
        return protocol == UniswapProtocol.V3 ? PoolProtocol.V3 : PoolProtocol.V4;
    }
}
