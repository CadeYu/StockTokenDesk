package dev.stocktokendesk.market.activity;

import static dev.stocktokendesk.RobinhoodChain.MAINNET_ID;

import dev.stocktokendesk.api.ApiFailure;
import dev.stocktokendesk.market.index.PoolActivityRepository;
import dev.stocktokendesk.market.index.PoolSyncCoordinator;
import dev.stocktokendesk.market.index.PoolSyncJobStatus;
import dev.stocktokendesk.market.quote.VerifiedRoutes;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

@Service
final class PoolActivityService {
    private static final Logger LOGGER = LoggerFactory.getLogger(PoolActivityService.class);
    private static final String INDEX_SOURCE = "RPC_INDEXER";

    private final PoolActivityRepository repository;
    private final Optional<PoolSyncCoordinator> coordinator;
    private final Clock clock;

    @Autowired
    PoolActivityService(PoolActivityRepository repository, Optional<PoolSyncCoordinator> coordinator) {
        this(repository, coordinator, Clock.systemUTC());
    }

    PoolActivityService(PoolActivityRepository repository, Optional<PoolSyncCoordinator> coordinator, Clock clock) {
        this.repository = repository;
        this.coordinator = coordinator;
        this.clock = clock;
    }

    PoolActivitySnapshot.Window window(int chainId, String token, String window) {
        String address = token.toLowerCase(Locale.ROOT);
        if (chainId != MAINNET_ID || !PoolActivitySnapshot.ADDRESS.matcher(address).matches()) {
            throw new ApiFailure(HttpStatus.BAD_REQUEST, "INVALID_TOKEN", "Unsupported market identity",
                    "activity.identity", null);
        }
        int hours = switch (window) {
            case "24h" -> PoolActivitySnapshot.HOURS_PER_DAY;
            case "7d" -> PoolActivitySnapshot.HOURS_PER_WEEK;
            default -> throw new ApiFailure(HttpStatus.BAD_REQUEST, "INVALID_WINDOW", "Choose 24h or 7d",
                    "activity.window", null);
        };
        Instant end = clock.instant().truncatedTo(ChronoUnit.HOURS);
        Instant start = end.minusSeconds((long) hours * PoolActivitySnapshot.HOUR_SECONDS);
        List<String> poolIds = VerifiedRoutes.REGISTRY.forStock(chainId, address).stream()
                .map(route -> route.poolId().toLowerCase(Locale.ROOT)).toList();
        PoolActivityQuery query = new PoolActivityQuery(chainId, address, poolIds, start, end,
                PoolActivitySnapshot.HOUR_SECONDS);
        Set<String> reviewedPoolIds = poolIds.stream().collect(Collectors.toUnmodifiableSet());
        try {
            PoolActivityResult result = readIndexedActivity(query);
            PoolActivitySnapshot.Window snapshot = PoolActivityAdapter.adapt(query, result, clock.instant(), reviewedPoolIds);
            if (shouldEnsure(query, snapshot)) {
                coordinator.ifPresent(value -> value.ensure(query, VerifiedRoutes.REGISTRY.forStock(chainId, address)));
            }
            return snapshot;
        } catch (RuntimeException failure) {
            LOGGER.warn("Pool activity read failed for chain {} and token {}", chainId, address, failure);
            throw new ApiFailure(HttpStatus.SERVICE_UNAVAILABLE, "POOL_ACTIVITY_UNAVAILABLE",
                    "Indexed pool activity unavailable", "activity.repository", failure);
        }
    }

    private static boolean shouldEnsure(PoolActivityQuery query, PoolActivitySnapshot.Window snapshot) {
        return snapshot.status() == PoolActivityStatus.EMPTY
                || snapshot.status() == PoolActivityStatus.SYNCING
                || (query.durationHours() == PoolActivitySnapshot.HOURS_PER_DAY
                        && snapshot.status() == PoolActivityStatus.STALE);
    }

    private PoolActivityResult readIndexedActivity(PoolActivityQuery query) {
        if (query.poolIds().isEmpty()) {
            return new PoolActivityResult(INDEX_SOURCE, 0, Instant.EPOCH, List.of());
        }
        List<PoolActivityRepository.PoolSwapObservation> observations = repository.findSwaps(query.chainId(),
                query.tokenAddress(), query.poolIds(), query.startTime(), query.endTime());
        List<PoolActivityRepository.PoolCheckpointObservation> checkpoints = repository.findCheckpoints(query.chainId(),
                query.poolIds());
        List<PoolActivityRepository.RecentCoverageObservation> recentCoverage = repository.findRecentCoverage(
                query.chainId(), query.poolIds(), query.startTime(), query.endTime());
        long lastIndexedBlock = checkpoints.stream()
                .mapToLong(PoolActivityRepository.PoolCheckpointObservation::lastScannedBlock).max().orElse(0L);
        Instant lastIndexedAt = checkpoints.stream()
                .map(PoolActivityRepository.PoolCheckpointObservation::lastScannedAt)
                .max(Instant::compareTo).orElse(Instant.EPOCH);
        boolean recentWindowStarted = !recentCoverage.isEmpty();
        boolean recentWindowComplete = query.poolIds().stream().allMatch(poolId -> {
            List<PoolActivityRepository.RecentCoverageObservation> poolCoverage = recentCoverage.stream()
                    .filter(observation -> observation.poolId().equalsIgnoreCase(poolId))
                    .toList();
            return coversCompleteRecentWindow(poolCoverage);
        });
        for (PoolActivityRepository.RecentCoverageObservation observation : recentCoverage) {
            if (observation.status() == PoolSyncJobStatus.SUCCEEDED) {
                lastIndexedBlock = Math.max(lastIndexedBlock, observation.toBlock());
                if (recentWindowComplete && query.endTime().isAfter(lastIndexedAt)) {
                    lastIndexedAt = query.endTime();
                }
            }
        }
        List<PoolActivityResult.Swap> swaps = observations.stream()
                .map(observation -> new PoolActivityResult.Swap(observation.id(), observation.poolId(),
                        observation.protocol(), observation.observedAt(), observation.blockNumber(),
                        observation.settlementAmountRaw()))
                .toList();
        boolean recentWindowPending = query.durationHours() == PoolActivitySnapshot.HOURS_PER_DAY
                && !recentWindowComplete;
        return new PoolActivityResult(INDEX_SOURCE, lastIndexedBlock, lastIndexedAt, swaps,
                PoolActivityFreshnessBasis.INDEXED_BLOCK, recentWindowComplete, recentWindowStarted,
                recentWindowPending);
    }

    private static boolean coversCompleteRecentWindow(
            List<PoolActivityRepository.RecentCoverageObservation> observations) {
        if (observations.isEmpty()) {
            return false;
        }
        long expectedStart = observations.stream().mapToLong(
                PoolActivityRepository.RecentCoverageObservation::fromBlock).min().orElse(Long.MAX_VALUE);
        long expectedEnd = observations.stream().mapToLong(
                PoolActivityRepository.RecentCoverageObservation::toBlock).max().orElse(Long.MIN_VALUE);
        long cursor = expectedStart;
        for (PoolActivityRepository.RecentCoverageObservation observation : observations) {
            if (observation.status() != PoolSyncJobStatus.SUCCEEDED) {
                continue;
            }
            if (observation.fromBlock() > cursor) {
                return false;
            }
            if (observation.toBlock() >= cursor) {
                cursor = observation.toBlock() + 1;
            }
        }
        return cursor > expectedEnd;
    }
}
