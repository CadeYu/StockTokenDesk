package dev.stocktokendesk.market.activity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Instant;
import org.junit.jupiter.api.Test;

class PoolActivityResultTest {
    @Test
    void emptyFactoryUsesStableNoActivityState() {
        PoolActivityResult result = PoolActivityResult.empty("RPC_INDEXER");

        assertEquals(0L, result.lastIndexedBlock());
        assertEquals(Instant.EPOCH, result.lastIndexedAt());
        assertEquals(Instant.EPOCH, result.lastSyncedAt());
        assertTrue(result.swaps().isEmpty());
        assertEquals(PoolActivityFreshnessBasis.INDEXED_BLOCK, result.freshnessBasis());
        assertFalse(result.recentWindowComplete());
        assertFalse(result.recentWindowStarted());
        assertFalse(result.recentWindowPending());
    }
}
