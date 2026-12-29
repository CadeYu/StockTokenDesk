package dev.stocktokendesk.market.activity;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;

class PoolActivityStatusResolverTest {
    private static final Instant INDEXED_AT = Instant.parse("2026-12-29T12:00:00Z");
    private static final Instant NOW = Instant.parse("2026-12-29T12:30:00Z");

    @Test
    void mapsMissingActivityToEmptyOnlyWhenCoverageExists() {
        PoolActivityResult result = PoolActivityResult.empty("RPC_INDEXER");

        assertEquals(PoolActivityStatus.EMPTY, resolve(result, true, true));
        assertEquals(PoolActivityStatus.SYNCING, resolve(result, false, false));
    }

    @Test
    void prioritizesPendingAndIncompleteRecentWindows() {
        assertEquals(PoolActivityStatus.SYNCING, resolve(result(false, true, true), true, true));
        assertEquals(PoolActivityStatus.SYNCING, resolve(result(true, false, true), true, true));
    }

    @Test
    void distinguishesStaleCompleteAndIncompleteIndexedResults() {
        PoolActivityResult indexed = result(false, false, false);
        assertEquals(PoolActivityStatus.AVAILABLE, resolve(indexed, true, true));
        assertEquals(PoolActivityStatus.SYNCING, resolve(indexed, false, true));

        PoolActivityResult stale = new PoolActivityResult("RPC_INDEXER", 1,
                INDEXED_AT.minus(PoolActivityDefaults.STALE_AFTER).minusSeconds(1), INDEXED_AT,
                List.of(), PoolActivityFreshnessBasis.INDEXED_BLOCK, false, false, false);
        assertEquals(PoolActivityStatus.STALE, resolve(stale, true, true));
    }

    private static PoolActivityStatus resolve(PoolActivityResult result, boolean completeCoverage, boolean hasCoverage) {
        return PoolActivityStatusResolver.resolve(result, NOW, completeCoverage, hasCoverage);
    }

    private static PoolActivityResult result(boolean recentStarted, boolean recentComplete, boolean recentPending) {
        return new PoolActivityResult("RPC_INDEXER", 1, INDEXED_AT, INDEXED_AT, List.of(),
                PoolActivityFreshnessBasis.INDEXED_BLOCK, recentComplete, recentStarted, recentPending);
    }
}
