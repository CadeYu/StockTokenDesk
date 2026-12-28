package dev.stocktokendesk.market.activity;

import java.math.BigInteger;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

final class PoolActivityAdapter {
    private static final Duration STALE_AFTER = Duration.ofHours(2);
    private static final Pattern POOL = Pattern.compile("0x(?:[0-9a-f]{40}|[0-9a-f]{64})");
    private static final Pattern RAW = Pattern.compile("0|[1-9][0-9]{0,99}");
    private static final Set<String> PROTOCOLS = Set.of("V3", "V4");

    private PoolActivityAdapter() {
    }

    static PoolActivitySnapshot.Window adapt(PoolActivityQuery query, PoolActivityResult result, Instant now,
            Set<String> reviewedPoolIds) {
        int bucketCount = bucketCount(query);
        Map<String, MutablePool> pools = new HashMap<>();
        Set<String> seenSwapIds = new HashSet<>();
        Instant coverageEnd = result.lastIndexedAt().isBefore(query.endTime()) ? result.lastIndexedAt() : query.endTime();
        List<Boolean> coverage = Duration.between(query.startTime(), query.endTime()).toHours() == PoolActivitySnapshot.HOURS_PER_DAY && result.recentWindowComplete()
                ? java.util.Collections.nCopies(bucketCount, Boolean.TRUE)
                : coverage(query, coverageEnd, bucketCount);

        for (PoolActivityResult.Swap swap : result.swaps()) {
            String poolId = swap.poolId().toLowerCase(Locale.ROOT);
            String protocol = swap.protocol().toUpperCase(Locale.ROOT);
            if (!POOL.matcher(poolId).matches() || !reviewedPoolIds.contains(poolId) || !PROTOCOLS.contains(protocol)
                    || !seenSwapIds.add(swap.id()) || swap.observedAt().isBefore(query.startTime())
                    || !swap.observedAt().isBefore(query.endTime()) || !RAW.matcher(swap.settlementAmountRaw()).matches()) {
                throw invalidResult();
            }
            long offsetSeconds = Duration.between(query.startTime(), swap.observedAt()).getSeconds();
            int bucket = Math.toIntExact(offsetSeconds / query.bucketSeconds());
            // A partial index may already contain valid swaps in buckets whose absence is not yet proven.
            // Keep those observations visible and let the coverage/status fields explain the limitation.
            MutablePool pool = pools.computeIfAbsent(poolId, ignored -> new MutablePool(bucketCount));
            pool.volumeRaw.set(bucket, pool.volumeRaw.get(bucket).add(new BigInteger(swap.settlementAmountRaw())));
            pool.swapCount.set(bucket, pool.swapCount.get(bucket) + 1);
        }

        List<PoolActivitySnapshot.Pool> resultPools = new ArrayList<>();
        for (Map.Entry<String, MutablePool> entry : pools.entrySet()) {
            resultPools.add(new PoolActivitySnapshot.Pool(entry.getKey(), entry.getValue().volumeStrings(),
                    entry.getValue().swapCounts()));
        }
        resultPools.sort((left, right) -> left.poolId().compareTo(right.poolId()));
        boolean completeCoverage = true;
        boolean hasCoverage = false;
        for (Boolean covered : coverage) {
            if (covered) {
                hasCoverage = true;
            } else {
                completeCoverage = false;
            }
        }
        PoolActivityStatus status = result.lastIndexedAt().equals(Instant.EPOCH)
                ? (hasCoverage ? PoolActivityStatus.EMPTY : PoolActivityStatus.SYNCING)
                : result.recentWindowPending() ? PoolActivityStatus.SYNCING
                : result.recentWindowStarted() && !result.recentWindowComplete() ? PoolActivityStatus.SYNCING
                : now.isAfter(result.lastIndexedAt().plus(STALE_AFTER)) ? PoolActivityStatus.STALE
                : !completeCoverage ? PoolActivityStatus.SYNCING
                : PoolActivityStatus.AVAILABLE;
        return new PoolActivitySnapshot.Window(query.chainId(), query.tokenAddress().toLowerCase(Locale.ROOT),
                windowName(query), query.startTime().toString(), query.endTime().toString(), query.bucketSeconds(),
                coverage, resultPools, result.source(), result.lastIndexedAt().toString(),
                Long.toString(result.lastIndexedBlock()), result.freshnessBasis().name(), status);
    }

    private static List<Boolean> coverage(PoolActivityQuery query, Instant coverageEnd, int bucketCount) {
        List<Boolean> result = new ArrayList<>(bucketCount);
        for (int index = 0; index < bucketCount; index++) {
            Instant bucketEnd = query.startTime().plusSeconds((long) (index + 1) * query.bucketSeconds());
            result.add(!bucketEnd.isAfter(coverageEnd));
        }
        return List.copyOf(result);
    }

    private static int bucketCount(PoolActivityQuery query) {
        long seconds = Duration.between(query.startTime(), query.endTime()).getSeconds();
        if (seconds <= 0 || seconds % query.bucketSeconds() != 0 || seconds / query.bucketSeconds() > Integer.MAX_VALUE) {
            throw invalidResult();
        }
        return Math.toIntExact(seconds / query.bucketSeconds());
    }

    private static String windowName(PoolActivityQuery query) {
        long hours = Duration.between(query.startTime(), query.endTime()).toHours();
        if (hours == PoolActivitySnapshot.HOURS_PER_DAY) {
            return "24h";
        }
        if (hours == PoolActivitySnapshot.HOURS_PER_WEEK) {
            return "7d";
        }
        throw invalidResult();
    }

    private static IllegalArgumentException invalidResult() {
        return new IllegalArgumentException("Invalid pool activity result");
    }

    private static final class MutablePool {
        private final List<BigInteger> volumeRaw;
        private final List<Integer> swapCount;

        private MutablePool(int bucketCount) {
            volumeRaw = new ArrayList<>();
            swapCount = new ArrayList<>();
            for (int index = 0; index < bucketCount; index++) {
                volumeRaw.add(BigInteger.ZERO);
                swapCount.add(0);
            }
        }

        private List<String> volumeStrings() {
            List<String> values = new ArrayList<>();
            for (BigInteger value : volumeRaw) {
                values.add(value.toString());
            }
            return values;
        }

        private List<Integer> swapCounts() {
            return List.copyOf(swapCount);
        }
    }
}
