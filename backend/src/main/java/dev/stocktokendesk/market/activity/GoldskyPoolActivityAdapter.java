package dev.stocktokendesk.market.activity;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

final class GoldskyPoolActivityAdapter {
    private static final Duration STALE_AFTER = Duration.ofHours(2);
    private static final Pattern POOL = Pattern.compile("0x(?:[0-9a-f]{40}|[0-9a-f]{64})");
    private static final Pattern RAW = Pattern.compile("0|[1-9][0-9]{0,99}");

    private GoldskyPoolActivityAdapter() {
    }

    static PoolActivitySnapshot.Window adapt(PoolActivityQuery query, GoldskyPoolActivityResult result, Instant now,
            Set<String> reviewedPoolIds) {
        int bucketCount = bucketCount(query);
        if (result.coverage().size() != bucketCount) {
            throw invalidResult();
        }

        List<PoolActivitySnapshot.Pool> pools = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (GoldskyPoolActivityResult.Pool pool : result.pools()) {
            String poolId = pool.poolId().toLowerCase(Locale.ROOT);
            if (!POOL.matcher(poolId).matches() || !reviewedPoolIds.contains(poolId) || !seen.add(poolId)
                    || pool.volumeRaw().size() != bucketCount || pool.swapCount().size() != bucketCount) {
                throw invalidResult();
            }
            List<String> volumeRaw = List.copyOf(pool.volumeRaw());
            List<Integer> swapCount = List.copyOf(pool.swapCount());
            for (int index = 0; index < bucketCount; index++) {
                String raw = volumeRaw.get(index);
                Integer count = swapCount.get(index);
                if (raw == null || !RAW.matcher(raw).matches() || count == null || count < 0
                        || (count == 0 && !raw.equals("0"))) {
                    throw invalidResult();
                }
            }
            pools.add(new PoolActivitySnapshot.Pool(poolId, volumeRaw, swapCount));
        }

        PoolActivityStatus status = pools.isEmpty() ? PoolActivityStatus.EMPTY
                : now.isAfter(result.lastIndexedAt().plus(STALE_AFTER)) ? PoolActivityStatus.STALE
                : PoolActivityStatus.AVAILABLE;
        return new PoolActivitySnapshot.Window(query.chainId(), query.tokenAddress().toLowerCase(Locale.ROOT),
                windowName(query), query.startTime().toString(), query.endTime().toString(), query.bucketSeconds(),
                result.coverage(), pools, result.source(), result.lastIndexedAt().toString(), status);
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
        return new IllegalArgumentException("Invalid Goldsky pool activity result");
    }
}
