package dev.stocktokendesk.market.activity;

import java.time.Instant;

final class PoolActivityStatusResolver {
    private PoolActivityStatusResolver() {
    }

    static PoolActivityStatus resolve(PoolActivityResult result, Instant now, boolean completeCoverage,
            boolean hasCoverage) {
        if (!result.hasIndexedActivity()) {
            return hasCoverage ? PoolActivityStatus.EMPTY : PoolActivityStatus.SYNCING;
        }
        if (result.recentWindowPending() || (result.recentWindowStarted() && !result.recentWindowComplete())) {
            return PoolActivityStatus.SYNCING;
        }
        if (now.isAfter(result.lastIndexedAt().plus(PoolActivityDefaults.STALE_AFTER))) {
            return PoolActivityStatus.STALE;
        }
        return completeCoverage ? PoolActivityStatus.AVAILABLE : PoolActivityStatus.SYNCING;
    }
}
