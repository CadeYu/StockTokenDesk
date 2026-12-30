package dev.stocktokendesk.market.index;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sun.net.httpserver.HttpServer;
import dev.stocktokendesk.market.activity.PoolActivityQuery;
import dev.stocktokendesk.market.activity.PoolActivityWindow;
import dev.stocktokendesk.market.quote.VerifiedRoute;
import dev.stocktokendesk.market.quote.VerifiedRoutes;
import dev.stocktokendesk.market.rpc.MarketRpc;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executor;
import org.junit.jupiter.api.Test;

class PoolSyncCoordinatorTest {
    private static final Instant NOW = Instant.parse("2026-12-28T12:00:00Z");

    @Test
    void recentSchedulingUsesThePerPoolCursorAndDoesNotDuplicateActiveJobs() throws Exception {
        long cutoff = VerifiedRoutes.metadata().cutoffBlock();
        HttpServer server = rpcServer(cutoff, cutoff + 4_000);
        try {
            CapturingJobs jobs = new CapturingJobs();
            jobs.recentCheckpoint = cutoff + 123;
            PoolSyncCoordinator coordinator = new PoolSyncCoordinator(jobs, emptyActivityRepository(),
                    new MarketRpc(URI.create("http://127.0.0.1:" + server.getAddress().getPort())),
                    Runnable::run, 1_000, Clock.fixed(NOW, ZoneOffset.UTC));

            coordinator.ensureRecent();
            int firstCount = recentJobCount(jobs.jobs);
            coordinator.ensureRecent();

            assertTrue(firstCount > 0);
            assertEquals(firstCount, recentJobCount(jobs.jobs));
            for (PoolSyncJob job : jobs.jobs) {
                if (job.jobType() == PoolSyncJobType.RECENT) {
                    assertEquals(cutoff + 124, job.fromBlock());
                    assertFalse(job.fromBlock() > job.toBlock());
                }
            }
        } finally {
            server.stop(0);
        }
    }

    private static int recentJobCount(List<PoolSyncJob> jobs) {
        int count = 0;
        for (PoolSyncJob job : jobs) {
            if (job.jobType() == PoolSyncJobType.RECENT) count++;
        }
        return count;
    }

    @Test
    void enqueuesRecentBeforeHistoricalBackfillWithStableHourlyWindow() throws Exception {
        VerifiedRoute route = findAnyRoute();
        long cutoff = VerifiedRoutes.metadata().cutoffBlock();
        long head = cutoff + 4_000;
        HttpServer server = rpcServer(cutoff, head);
        try {
            CapturingJobs jobs = new CapturingJobs();
            PoolActivityRepository activity = new PoolActivityRepository() {
                @Override
                public List<PoolSwapObservation> findSwaps(int chainId, String tokenAddress, List<String> poolIds,
                        Instant startTime, Instant endTime) { return List.of(); }
                @Override
                public List<PoolHourObservation> findHours(int chainId, String tokenAddress, List<String> poolIds,
                        Instant startTime, Instant endTime) {
                    return List.of();
                }

                @Override
                public List<PoolCheckpointObservation> findCheckpoints(int chainId, List<String> poolIds) {
                    return List.of();
                }
                @Override
                public List<RecentCoverageObservation> findRecentCoverage(int chainId, List<String> poolIds,
                        Instant windowStart, Instant windowEnd) { return List.of(); }
            };
            PoolSyncCoordinator coordinator = new PoolSyncCoordinator(jobs, activity,
                    new MarketRpc(URI.create("http://127.0.0.1:" + server.getAddress().getPort())),
                    Runnable::run, 1_000, Clock.fixed(NOW, ZoneOffset.UTC));
            PoolActivityQuery query = new PoolActivityQuery(4663, route.stock().address(),
                    List.of(route.poolId()), NOW.minusSeconds(24 * 3600L), NOW, 3600);

            coordinator.ensure(query, List.of(route));

            boolean recentFound = false;
            boolean backfillFound = false;
            for (PoolSyncJob job : jobs.jobs) {
                if (job.jobType() == PoolSyncJobType.RECENT) recentFound = true;
                if (job.jobType() == PoolSyncJobType.BACKFILL) backfillFound = true;
            }
            assertTrue(recentFound);
            assertTrue(backfillFound);
            assertEquals(PoolSyncJobType.RECENT, jobs.jobs.getLast().jobType());
            PoolSyncJob recent = jobs.jobs.getLast();
            assertEquals(NOW.minusSeconds(24 * 3600L), recent.windowStart());
            assertEquals(NOW, recent.windowEnd());
        } finally {
            server.stop(0);
        }
    }

    @Test
    void keepsEnqueuingTheCurrentRecentWindowAfterHistoricalCheckpointReachesHead() throws Exception {
        VerifiedRoute route = findAnyRoute();
        long cutoff = VerifiedRoutes.metadata().cutoffBlock();
        long head = cutoff + 4_000;
        HttpServer server = rpcServer(cutoff, head);
        try {
            CapturingJobs jobs = new CapturingJobs();
            PoolActivityRepository activity = activityWithCheckpoint(route, head);
            PoolSyncCoordinator coordinator = new PoolSyncCoordinator(jobs, activity,
                    new MarketRpc(URI.create("http://127.0.0.1:" + server.getAddress().getPort())),
                    Runnable::run, 1_000, Clock.fixed(NOW, ZoneOffset.UTC));
            PoolActivityQuery query = new PoolActivityQuery(4663, route.stock().address(),
                    List.of(route.poolId()), NOW.minusSeconds(24 * 3600L), NOW, 3600);

            coordinator.ensure(query, List.of(route));

            assertEquals(1, jobs.jobs.size());
            assertEquals(PoolSyncJobType.RECENT, jobs.jobs.getFirst().jobType());
        } finally {
            server.stop(0);
        }
    }

    @Test
    void keepsRecentJobAlignedWithTheRequestWindowWhenEnqueueRunsLater() throws Exception {
        VerifiedRoute route = findAnyRoute();
        long cutoff = VerifiedRoutes.metadata().cutoffBlock();
        HttpServer server = rpcServer(cutoff, cutoff + 4_000);
        try {
            CapturingJobs jobs = new CapturingJobs();
            PoolActivityRepository activity = emptyActivityRepository();
            Instant requestEnd = NOW.minusSeconds(3600L).plusSeconds(34L);
            PoolSyncCoordinator coordinator = new PoolSyncCoordinator(jobs, activity,
                    new MarketRpc(URI.create("http://127.0.0.1:" + server.getAddress().getPort())),
                    Runnable::run, 1_000, Clock.fixed(NOW, ZoneOffset.UTC));
            PoolActivityQuery request = new PoolActivityQuery(4663, route.stock().address(),
                    List.of(route.poolId()), requestEnd.minusSeconds(25 * 3600L), requestEnd, 3600);

            coordinator.ensure(request, List.of(route));

            PoolSyncJob recent = null;
            for (PoolSyncJob job : jobs.jobs) {
                if (job.jobType() == PoolSyncJobType.RECENT) {
                    recent = job;
                    break;
                }
            }
            if (recent == null) throw new AssertionError("Expected RECENT job");
            assertEquals(PoolActivityWindow.DAY.recentIndexWindowStart(requestEnd), recent.windowStart());
            assertEquals(PoolActivityWindow.DAY.recentIndexWindowEnd(requestEnd), recent.windowEnd());
        } finally {
            server.stop(0);
        }
    }

    private static PoolActivityRepository activityWithCheckpoint(VerifiedRoute route, long lastScannedBlock) {
        return new PoolActivityRepository() {
            @Override
            public List<PoolSwapObservation> findSwaps(int chainId, String tokenAddress, List<String> poolIds,
                    Instant startTime, Instant endTime) { return List.of(); }
            @Override
            public List<PoolHourObservation> findHours(int chainId, String tokenAddress, List<String> poolIds,
                    Instant startTime, Instant endTime) {
                return List.of();
            }

            @Override
            public List<PoolCheckpointObservation> findCheckpoints(int chainId, List<String> poolIds) {
                return List.of(new PoolCheckpointObservation(route.poolId(), lastScannedBlock,
                        NOW, NOW));
            }
            @Override
            public List<RecentCoverageObservation> findRecentCoverage(int chainId, List<String> poolIds,
                    Instant windowStart, Instant windowEnd) { return List.of(); }
        };
    }

    private static PoolActivityRepository emptyActivityRepository() {
        return new PoolActivityRepository() {
            @Override
            public List<PoolSwapObservation> findSwaps(int chainId, String tokenAddress, List<String> poolIds,
                    Instant startTime, Instant endTime) { return List.of(); }
            @Override
            public List<PoolHourObservation> findHours(int chainId, String tokenAddress, List<String> poolIds,
                    Instant startTime, Instant endTime) {
                return List.of();
            }

            @Override
            public List<PoolCheckpointObservation> findCheckpoints(int chainId, List<String> poolIds) {
                return List.of();
            }
            @Override
            public List<RecentCoverageObservation> findRecentCoverage(int chainId, List<String> poolIds,
                    Instant windowStart, Instant windowEnd) { return List.of(); }
        };
    }

    private static VerifiedRoute findAnyRoute() {
        List<VerifiedRoute> routes = VerifiedRoutes.REGISTRY.forStock(4663,
                "0xf0c4bf4c582cb3836e98394b1d4e7b7281101be8");
        if (routes.isEmpty()) throw new IllegalStateException("No verified route available");
        return routes.getFirst();
    }

    private static HttpServer rpcServer(long cutoff, long head) throws IOException {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            String request = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            int idStart = request.indexOf("\"id\":") + 5;
            int idEnd = request.indexOf(',', idStart);
            String id = request.substring(idStart, idEnd < 0 ? request.length() : idEnd).trim();
            String response;
            if (request.contains("eth_blockNumber")) {
                response = "{\"jsonrpc\":\"2.0\",\"id\":" + id + ",\"result\":\"0x"
                        + Long.toHexString(head) + "\"}";
            } else {
                int marker = request.indexOf("0x", request.indexOf("eth_getBlockByNumber"));
                int end = request.indexOf('"', marker + 2);
                long block = Long.parseLong(request.substring(marker + 2, end), 16);
                long timestamp = Instant.parse(VerifiedRoutes.metadata().cutoffTime()).getEpochSecond()
                        + Math.max(0L, block - cutoff) * 60L;
                response = "{\"jsonrpc\":\"2.0\",\"id\":" + id + ",\"result\":{\"timestamp\":\"0x"
                        + Long.toHexString(timestamp) + "\"}}";
            }
            byte[] bytes = response.getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(200, bytes.length);
            exchange.getResponseBody().write(bytes);
            exchange.close();
        });
        server.start();
        return server;
    }

    private static final class CapturingJobs implements PoolSyncJobRepository {
        private final List<PoolSyncJob> jobs = new ArrayList<>();
        private Long recentCheckpoint;

        @Override
        public List<PoolSyncJob> findClaimable(Instant now, int limit, List<PoolSyncJobType> jobTypes) {
            return List.of();
        }

        @Override
        public boolean hasActiveRecent(int chainId, PoolProtocol protocol, String poolId) {
            for (PoolSyncJob job : jobs) {
                if (job.jobType() == PoolSyncJobType.RECENT && job.chainId() == chainId
                        && job.protocol() == protocol && job.poolId().equalsIgnoreCase(poolId)
                        && job.status() != PoolSyncJobStatus.SUCCEEDED) {
                    return true;
                }
            }
            return false;
        }

        @Override
        public Long findRecentCheckpoint(int chainId, PoolProtocol protocol, String poolId) {
            return recentCheckpoint;
        }

        @Override
        public int enqueue(PoolSyncJob job) {
            jobs.add(job);
            return 1;
        }

        @Override
        public int claim(long id, String owner, Instant now, Instant leaseUntil) { return 0; }
        @Override
        public int insertEvent(PoolSwapEvent event) { return 0; }
        @Override
        public int upsertCheckpoint(PoolCheckpoint checkpoint, Instant updatedAt) { return 0; }
        @Override
        public int complete(long id, String owner, Instant updatedAt, Instant scannedThroughAt) { return 0; }
        @Override
        public int fail(long id, String owner, PoolSyncJobStatus status, int attemptCount,
                Instant nextAttemptAt, String lastError, Instant updatedAt) { return 0; }
    }
}
