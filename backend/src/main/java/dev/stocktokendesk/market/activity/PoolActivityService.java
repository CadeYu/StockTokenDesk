package dev.stocktokendesk.market.activity;

import static dev.stocktokendesk.RobinhoodChain.MAINNET_ID;

import dev.stocktokendesk.api.ApiErrorCode;
import dev.stocktokendesk.api.ApiFailure;
import dev.stocktokendesk.chain.BlockNumberFormat;
import dev.stocktokendesk.market.MarketIdentity;
import dev.stocktokendesk.market.index.PoolActivityRepository;
import dev.stocktokendesk.market.index.PoolProtocol;
import dev.stocktokendesk.market.index.PoolSyncCoordinator;
import dev.stocktokendesk.market.index.PoolSyncJobStatus;
import dev.stocktokendesk.market.quote.VerifiedRoute;
import dev.stocktokendesk.market.quote.VerifiedRoutes;
import dev.stocktokendesk.market.rpc.MarketRpc;
import java.io.IOException;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

@Service
final class PoolActivityService {
    private static final Logger LOGGER = LoggerFactory.getLogger(PoolActivityService.class);
    private static final String INDEX_SOURCE = PoolActivitySource.RPC_INDEXER.key();
    private static final PoolActivityWindow RECENT_ACTIVITY_WINDOW = PoolActivityWindow.DAY;

    private final PoolActivityRepository repository;
    private final Optional<PoolSyncCoordinator> coordinator;
    private final Optional<MarketRpc> rpc;
    private final Clock clock;

    @Autowired
    PoolActivityService(PoolActivityRepository repository, Optional<PoolSyncCoordinator> coordinator,
            Optional<MarketRpc> rpc) {
        this(repository, coordinator, rpc, Clock.systemUTC());
    }

    PoolActivityService(PoolActivityRepository repository, Optional<PoolSyncCoordinator> coordinator, Clock clock) {
        this(repository, coordinator, Optional.empty(), clock);
    }

    PoolActivityService(PoolActivityRepository repository, Optional<PoolSyncCoordinator> coordinator,
            Optional<MarketRpc> rpc, Clock clock) {
        this.repository = repository;
        this.coordinator = coordinator;
        this.rpc = rpc;
        this.clock = clock;
    }

    PoolActivitySnapshot.Window window(int chainId, String token, String window) {
        String address = token.toLowerCase(Locale.ROOT);
        if (chainId != MAINNET_ID || !MarketIdentity.isTokenAddress(address)) {
            throw new ApiFailure(HttpStatus.BAD_REQUEST, ApiErrorCode.INVALID_TOKEN.value(), "Unsupported market identity",
                    "activity.identity", null);
        }
        PoolActivityWindow activityWindow;
        try {
            activityWindow = PoolActivityWindow.parse(window);
        } catch (IllegalArgumentException failure) {
            throw new ApiFailure(HttpStatus.BAD_REQUEST, ApiErrorCode.INVALID_WINDOW.value(),
                    "Choose " + PoolActivityWindow.supportedLabels(),
                    "activity.window", failure);
        }
        Instant now = currentChainTime();
        Instant start = now.minus(activityWindow.duration());
        List<String> poolIds = new ArrayList<>();
        for (VerifiedRoute route : VerifiedRoutes.REGISTRY.forStock(chainId, address)) {
            poolIds.add(route.poolId().toLowerCase(Locale.ROOT));
        }
        PoolActivityQuery query = new PoolActivityQuery(chainId, address, poolIds, start, now,
                PoolActivitySnapshot.HOUR_SECONDS);
        Set<String> reviewedPoolIds = Set.copyOf(new HashSet<>(poolIds));
        try {
            PoolActivityResult result = readIndexedActivity(query);
            PoolActivitySnapshot.Window snapshot = PoolActivityAdapter.adapt(query, result, now, reviewedPoolIds);
            if (shouldEnsure(activityWindow, snapshot)) {
                coordinator.ifPresent(value -> value.ensure(query, VerifiedRoutes.REGISTRY.forStock(chainId, address)));
            }
            return snapshot;
        } catch (RuntimeException failure) {
            LOGGER.warn("Pool activity read failed for chain {} and token {}", chainId, address, failure);
            throw new ApiFailure(HttpStatus.SERVICE_UNAVAILABLE, ApiErrorCode.POOL_ACTIVITY_UNAVAILABLE.value(),
                    "Indexed pool activity unavailable", "activity.repository", failure);
        }
    }

    private static boolean shouldEnsure(PoolActivityWindow activityWindow, PoolActivitySnapshot.Window snapshot) {
        return snapshot.status() == PoolActivityStatus.EMPTY
                || snapshot.status() == PoolActivityStatus.SYNCING
                || (activityWindow == RECENT_ACTIVITY_WINDOW && snapshot.status() == PoolActivityStatus.STALE);
    }

    private PoolActivityResult readIndexedActivity(PoolActivityQuery query) {
        if (query.poolIds().isEmpty()) {
            return PoolActivityResult.empty(INDEX_SOURCE);
        }
        List<PoolActivityRepository.PoolSwapObservation> observations = repository.findSwaps(query.chainId(),
                query.tokenAddress(), query.poolIds(), query.startTime(), query.endTime());
        List<PoolActivityRepository.PoolCheckpointObservation> checkpoints = repository.findCheckpoints(query.chainId(),
                query.poolIds());
        List<PoolActivityRepository.RecentCoverageObservation> recentCoverage = recentCoverage(query);
        long lastIndexedBlock = PoolActivityDefaults.NO_INDEXED_BLOCK;
        Instant lastIndexedAt = PoolActivityDefaults.NO_OBSERVED_TIME;
        Instant lastSyncedAt = PoolActivityDefaults.NO_OBSERVED_TIME;
        for (PoolActivityRepository.PoolCheckpointObservation checkpoint : checkpoints) {
            lastIndexedBlock = Math.max(lastIndexedBlock, checkpoint.lastScannedBlock());
            if (checkpoint.lastScannedAt().isAfter(lastIndexedAt)) {
                lastIndexedAt = checkpoint.lastScannedAt();
            }
            if (checkpoint.updatedAt().isAfter(lastSyncedAt)) {
                lastSyncedAt = checkpoint.updatedAt();
            }
        }
        boolean recentWindowStarted = !recentCoverage.isEmpty();
        boolean recentWindowComplete = true;
        for (String poolId : query.poolIds()) {
            List<PoolActivityRepository.RecentCoverageObservation> poolCoverage = new ArrayList<>();
            for (PoolActivityRepository.RecentCoverageObservation observation : recentCoverage) {
                if (observation.poolId().equalsIgnoreCase(poolId)) {
                    poolCoverage.add(observation);
                }
            }
            if (!coversCompleteRecentWindow(poolCoverage, query.endTime())) {
                recentWindowComplete = false;
                break;
            }
        }
        for (PoolActivityRepository.RecentCoverageObservation observation : recentCoverage) {
            if (observation.status() == PoolSyncJobStatus.SUCCEEDED) {
                lastIndexedBlock = Math.max(lastIndexedBlock, observation.toBlock());
                Instant scannedThroughAt = observation.scannedThroughAt() == null
                        ? observation.windowEnd() : observation.scannedThroughAt();
                if (scannedThroughAt.isAfter(query.endTime())) {
                    scannedThroughAt = query.endTime();
                }
                if (scannedThroughAt.isAfter(lastIndexedAt)) {
                    lastIndexedAt = scannedThroughAt;
                }
                if (observation.completedAt() != null && observation.completedAt().isAfter(lastSyncedAt)) {
                    lastSyncedAt = observation.completedAt();
                }
            }
        }
        List<PoolActivityResult.Swap> swaps = new ArrayList<>();
        for (PoolActivityRepository.PoolSwapObservation observation : observations) {
            swaps.add(new PoolActivityResult.Swap(observation.id(), observation.poolId(),
                    PoolProtocol.parse(observation.protocol()), observation.observedAt(), observation.blockNumber(),
                    observation.settlementAmountRaw()));
        }
        boolean recentWindowPending = RECENT_ACTIVITY_WINDOW.matches(query.duration())
                && !recentWindowComplete;
        return new PoolActivityResult(INDEX_SOURCE, lastIndexedBlock, lastIndexedAt, lastSyncedAt, swaps,
                PoolActivityFreshnessBasis.INDEXED_BLOCK, recentWindowComplete, recentWindowStarted,
                recentWindowPending);
    }

    private List<PoolActivityRepository.RecentCoverageObservation> recentCoverage(PoolActivityQuery query) {
        if (!RECENT_ACTIVITY_WINDOW.matches(query.duration())) {
            return List.of();
        }
        PoolActivityWindow recentWindow = RECENT_ACTIVITY_WINDOW;
        return repository.findRecentCoverage(query.chainId(), query.poolIds(),
                recentWindow.recentIndexWindowStart(query.endTime()),
                recentWindow.recentIndexWindowEnd(query.endTime()));
    }

    private static boolean coversCompleteRecentWindow(
            List<PoolActivityRepository.RecentCoverageObservation> observations, Instant requiredEnd) {
        if (observations.isEmpty()) {
            return false;
        }
        long expectedStart = PoolActivityDefaults.NO_COVERAGE_START;
        long expectedEnd = PoolActivityDefaults.NO_COVERAGE_END;
        for (PoolActivityRepository.RecentCoverageObservation observation : observations) {
            expectedStart = Math.min(expectedStart, observation.fromBlock());
            expectedEnd = Math.max(expectedEnd, observation.toBlock());
        }
        long cursor = expectedStart;
        Instant latestScannedThroughAt = PoolActivityDefaults.NO_SCANNED_TIME;
        for (PoolActivityRepository.RecentCoverageObservation observation : observations) {
            if (observation.status() != PoolSyncJobStatus.SUCCEEDED) {
                continue;
            }
            if (observation.fromBlock() > cursor) {
                return false;
            }
            if (observation.toBlock() >= cursor) {
                cursor = BlockNumberFormat.after(observation.toBlock());
            }
            if (observation.scannedThroughAt() != null
                    && observation.scannedThroughAt().isAfter(latestScannedThroughAt)) {
                latestScannedThroughAt = observation.scannedThroughAt();
            }
        }
        return cursor > expectedEnd && !latestScannedThroughAt.isBefore(requiredEnd);
    }

    private Instant currentChainTime() {
        if (rpc.isEmpty()) {
            return clock.instant();
        }
        try {
            return rpc.get().latestBlockTimestamp();
        } catch (IOException failure) {
            throw new IllegalStateException("Unable to read the latest chain block time", failure);
        }
    }
}
