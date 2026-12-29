package dev.stocktokendesk.market.rpc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

class MarketRpcQuantityTest {
    @Test
    void formatsJsonRpcQuantitiesWithoutLeadingZeroes() {
        assertEquals("0x0", MarketRpc.quantity(0L));
        assertEquals("0x2a", MarketRpc.quantity(42L));
    }

    @Test
    void rejectsNegativeJsonRpcQuantities() {
        assertThrows(IllegalArgumentException.class, () -> MarketRpc.quantity(-1L));
    }
}
