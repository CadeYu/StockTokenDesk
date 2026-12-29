package dev.stocktokendesk.market.activity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;

class PoolActivityResultTest {
    @Test
    void emptyFactoryUsesStableNoActivityState() {
        PoolActivityResult result = PoolActivityResult.empty("RPC_INDEXER");

        assertEquals(PoolActivityDefaults.NO_INDEXED_BLOCK, result.lastIndexedBlock());
        assertEquals(PoolActivityDefaults.NO_OBSERVED_TIME, result.lastIndexedAt());
        assertEquals(PoolActivityDefaults.NO_OBSERVED_TIME, result.lastSyncedAt());
        assertFalse(result.hasIndexedActivity());
        assertTrue(result.swaps().isEmpty());
        assertEquals(PoolActivityFreshnessBasis.INDEXED_BLOCK, result.freshnessBasis());
        assertFalse(result.recentWindowComplete());
        assertFalse(result.recentWindowStarted());
        assertFalse(result.recentWindowPending());
    }

    @Test
    void reportsIndexedActivityFromItsObservationTimestamp() {
        PoolActivityResult result = new PoolActivityResult("RPC_INDEXER", 42,
                Instant.parse("2026-12-29T00:00:00Z"), List.of());

        assertTrue(result.hasIndexedActivity());
    }
}
