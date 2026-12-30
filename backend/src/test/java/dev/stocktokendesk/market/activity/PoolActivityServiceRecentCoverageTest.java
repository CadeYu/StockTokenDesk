package dev.stocktokendesk.market.activity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.stocktokendesk.market.index.PoolActivityRepository;
import dev.stocktokendesk.market.index.PoolSyncJobStatus;
import dev.stocktokendesk.market.quote.VerifiedRoute;
import dev.stocktokendesk.market.quote.VerifiedRoutes;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class PoolActivityServiceRecentCoverageTest {
    private static final Instant NOW = Instant.parse("2026-12-28T12:00:00Z");
    private static final Instant NON_ALIGNED_NOW = Instant.parse("2026-12-28T12:34:56Z");

    @Test
    void keepsTwentyFourHourWindowSyncingUntilEveryBlockSegmentSucceeds() {
        List<VerifiedRoute> routes = VerifiedRoutes.REGISTRY.forStock(4663, firstToken());
        FakeRepository repository = new FakeRepository(coverage(routes, PoolSyncJobStatus.SUCCEEDED,
                PoolSyncJobStatus.PENDING));
        PoolActivityService service = new PoolActivityService(repository, Optional.empty(), fixedClock());

        PoolActivitySnapshot.Window snapshot = service.window(4663, firstToken(), "24h");

        assertEquals(PoolActivityStatus.SYNCING, snapshot.status());
        assertFalse(allCovered(snapshot));
    }

    @Test
    void marksTwentyFourHourWindowCompleteOnlyAfterAllSegmentsSucceed() {
        List<VerifiedRoute> routes = VerifiedRoutes.REGISTRY.forStock(4663, firstToken());
        FakeRepository repository = new FakeRepository(coverage(routes, PoolSyncJobStatus.SUCCEEDED,
                PoolSyncJobStatus.SUCCEEDED));
        PoolActivityService service = new PoolActivityService(repository, Optional.empty(), fixedClock());

        PoolActivitySnapshot.Window snapshot = service.window(4663, firstToken(), "24h");

        assertEquals(PoolActivityStatus.AVAILABLE, snapshot.status());
        assertTrue(allCovered(snapshot));
        assertEquals("299", snapshot.indexedThroughBlock());
    }

    @Test
    void reportsTheWorkerSyncTimeSeparatelyFromTheStableCoverageBoundary() {
        List<VerifiedRoute> routes = VerifiedRoutes.REGISTRY.forStock(4663, firstToken());
        Instant syncedAt = NON_ALIGNED_NOW.minusSeconds(30);
        List<PoolActivityRepository.RecentCoverageObservation> observations = new java.util.ArrayList<>();
        for (VerifiedRoute route : routes) {
            observations.add(recent(route, NOW.minusSeconds(24 * 3600L), NOW, 100, 199,
                    PoolSyncJobStatus.SUCCEEDED, syncedAt, NOW));
            observations.add(recent(route, NOW.minusSeconds(24 * 3600L), NOW, 200, 299,
                    PoolSyncJobStatus.SUCCEEDED, syncedAt, NOW));
        }
        PoolActivityService service = new PoolActivityService(new FakeRepository(observations), Optional.empty(),
                fixedClock());

        PoolActivitySnapshot.Window snapshot = service.window(4663, firstToken(), "24h");

        assertEquals(NOW, Instant.parse(snapshot.lastIndexedAt()));
        assertEquals(syncedAt, Instant.parse(snapshot.lastSyncedAt()));
    }

    @Test
    void clampsActivityToTheCompletedHourlyBoundary() {
        List<VerifiedRoute> routes = VerifiedRoutes.REGISTRY.forStock(4663, firstToken());
        Instant scannedThroughAt = NON_ALIGNED_NOW.minusSeconds(26);
        List<PoolActivityRepository.RecentCoverageObservation> observations = new java.util.ArrayList<>();
        Instant windowEnd = NON_ALIGNED_NOW;
        Instant indexWindowEnd = PoolActivityWindow.DAY.recentIndexWindowEnd(windowEnd);
        Instant windowStart = PoolActivityWindow.DAY.recentIndexWindowStart(windowEnd);
        for (VerifiedRoute route : routes) {
            observations.add(recent(route, windowStart, indexWindowEnd, 100, 199, PoolSyncJobStatus.SUCCEEDED,
                    NON_ALIGNED_NOW.minusSeconds(10), scannedThroughAt));
            observations.add(recent(route, windowStart, indexWindowEnd, 200, 299, PoolSyncJobStatus.SUCCEEDED,
                    NON_ALIGNED_NOW.minusSeconds(10), scannedThroughAt));
        }
        PoolActivityService service = new PoolActivityService(new FakeRepository(observations), Optional.empty(),
                Clock.fixed(NON_ALIGNED_NOW, ZoneOffset.UTC));

        PoolActivitySnapshot.Window snapshot = service.window(4663, firstToken(), "24h");

        assertEquals(NON_ALIGNED_NOW.truncatedTo(java.time.temporal.ChronoUnit.HOURS), Instant.parse(snapshot.lastIndexedAt()));
        assertEquals(PoolActivityStatus.AVAILABLE, snapshot.status());
    }

    @Test
    void marksTheCurrentTwentyFourHourWindowSyncingWhenOnlyAnOlderCheckpointExists() {
        List<VerifiedRoute> routes = VerifiedRoutes.REGISTRY.forStock(4663, firstToken());
        FakeRepository repository = new FakeRepository(List.of(), List.of(
                new PoolActivityRepository.PoolCheckpointObservation(routes.getFirst().poolId(), 299,
                        NOW.minusSeconds(3 * 3600L), NOW.minusSeconds(3 * 3600L))));
        PoolActivityService service = new PoolActivityService(repository, Optional.empty(), fixedClock());

        PoolActivitySnapshot.Window snapshot = service.window(4663, firstToken(), "24h");

        assertEquals(PoolActivityStatus.SYNCING, snapshot.status());
        assertFalse(allCovered(snapshot));
    }

    @Test
    void usesCompletedHoursForTheActivityApiAndCoverage() {
        FakeRepository repository = new FakeRepository(List.of());
        PoolActivityService service = new PoolActivityService(repository, Optional.empty(),
                Clock.fixed(NON_ALIGNED_NOW, ZoneOffset.UTC));

        PoolActivitySnapshot.Window snapshot = service.window(4663, firstToken(), "24h");

        assertEquals(NON_ALIGNED_NOW.truncatedTo(java.time.temporal.ChronoUnit.HOURS).minusSeconds(24 * 3600L), Instant.parse(snapshot.startTime()));
        assertEquals(NON_ALIGNED_NOW.truncatedTo(java.time.temporal.ChronoUnit.HOURS), Instant.parse(snapshot.endTime()));
        assertEquals(null, repository.lastSwapStart);
        assertEquals(null, repository.lastSwapEnd);
        assertEquals(PoolActivityWindow.DAY.recentIndexWindowStart(NON_ALIGNED_NOW), repository.lastCoverageStart);
        assertEquals(PoolActivityWindow.DAY.recentIndexWindowEnd(NON_ALIGNED_NOW), repository.lastCoverageEnd);
    }

    @Test
    void doesNotUseRecentCoverageToCompleteSevenDayWindow() {
        List<VerifiedRoute> routes = VerifiedRoutes.REGISTRY.forStock(4663, firstToken());
        FakeRepository repository = new FakeRepository(coverage(routes, PoolSyncJobStatus.SUCCEEDED,
                PoolSyncJobStatus.SUCCEEDED));
        PoolActivityService service = new PoolActivityService(repository, Optional.empty(), fixedClock());

        PoolActivitySnapshot.Window snapshot = service.window(4663, firstToken(), "7d");

        assertEquals(PoolActivityStatus.SYNCING, snapshot.status());
        assertFalse(allCovered(snapshot));
    }

    private static String firstToken() {
        return "0xf0c4bf4c582cb3836e98394b1d4e7b7281101be8";
    }

    private static List<PoolActivityRepository.RecentCoverageObservation> coverage(List<VerifiedRoute> routes,
            PoolSyncJobStatus firstStatus, PoolSyncJobStatus secondStatus) {
        List<PoolActivityRepository.RecentCoverageObservation> result = new java.util.ArrayList<>();
        for (VerifiedRoute route : routes) {
            result.add(recent(route, 100, 199, firstStatus));
            result.add(recent(route, 200, 299, secondStatus));
        }
        return result;
    }

    private static PoolActivityRepository.RecentCoverageObservation recent(VerifiedRoute route, long fromBlock,
            long toBlock, PoolSyncJobStatus status) {
        return recent(route, NOW.minusSeconds(24 * 3600L), NOW, fromBlock, toBlock, status, NOW, NOW);
    }

    private static PoolActivityRepository.RecentCoverageObservation recent(VerifiedRoute route, Instant windowStart,
            Instant windowEnd, long fromBlock, long toBlock, PoolSyncJobStatus status, Instant completedAt,
            Instant scannedThroughAt) {
        return new PoolActivityRepository.RecentCoverageObservation(route.poolId().toLowerCase(), windowStart,
                windowEnd, fromBlock, toBlock, status, completedAt, scannedThroughAt);
    }

    private static Clock fixedClock() {
        return Clock.fixed(NOW, ZoneOffset.UTC);
    }

    private static final class FakeRepository implements PoolActivityRepository {
        private final List<RecentCoverageObservation> coverage;
        private final List<PoolCheckpointObservation> checkpoints;
        private Instant lastSwapStart;
        private Instant lastSwapEnd;
        private Instant lastCoverageStart;
        private Instant lastCoverageEnd;

        private FakeRepository(List<RecentCoverageObservation> coverage) {
            this(coverage, List.of());
        }

        private FakeRepository(List<RecentCoverageObservation> coverage,
                List<PoolCheckpointObservation> checkpoints) {
            this.coverage = List.copyOf(coverage);
            this.checkpoints = List.copyOf(checkpoints);
        }

        @Override
        public List<PoolSwapObservation> findSwaps(int chainId, String tokenAddress, List<String> poolIds,
                Instant startTime, Instant endTime) {
            lastSwapStart = startTime;
            lastSwapEnd = endTime;
            return List.of();
        }

        @Override
        public List<PoolHourObservation> findHours(int chainId, String tokenAddress, List<String> poolIds,
                Instant startTime, Instant endTime) {
            return List.of();
        }

        @Override
        public List<PoolCheckpointObservation> findCheckpoints(int chainId, List<String> poolIds) {
            return checkpoints;
        }

        @Override
        public List<RecentCoverageObservation> findRecentCoverage(int chainId, List<String> poolIds,
                Instant windowStart, Instant windowEnd) {
            lastCoverageStart = windowStart;
            lastCoverageEnd = windowEnd;
            List<RecentCoverageObservation> result = new java.util.ArrayList<>();
            for (RecentCoverageObservation observation : coverage) {
                if (observation.windowStart().equals(windowStart) && observation.windowEnd().equals(windowEnd)) {
                    result.add(observation);
                }
            }
            return result;
        }
    }

    private static boolean allCovered(PoolActivitySnapshot.Window snapshot) {
        for (Boolean covered : snapshot.coverage()) {
            if (!covered) return false;
        }
        return true;
    }
}
