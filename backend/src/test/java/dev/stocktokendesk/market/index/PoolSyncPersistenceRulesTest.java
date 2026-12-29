package dev.stocktokendesk.market.index;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class PoolSyncPersistenceRulesTest {
    @Test
    void acceptsOnlyTheExpectedSingleRowUpdate() {
        assertTrue(PoolSyncPersistenceRules.isExpectedSingleRowUpdate(1));
        assertFalse(PoolSyncPersistenceRules.isExpectedSingleRowUpdate(0));
        assertFalse(PoolSyncPersistenceRules.isExpectedSingleRowUpdate(2));
    }
}
