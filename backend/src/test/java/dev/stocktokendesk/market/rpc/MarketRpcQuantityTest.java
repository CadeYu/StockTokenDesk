package dev.stocktokendesk.market.rpc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.IOException;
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

    @Test
    void parsesJsonRpcQuantitiesWithTheSharedProtocolRules() throws IOException {
        assertEquals(42L, MarketRpc.quantity("0x2a", MarketRpcLimits.BLOCK_NUMBER_MAX_BITS));
    }

    @Test
    void rejectsMalformedJsonRpcQuantityText() {
        assertThrows(IOException.class, () -> MarketRpc.quantity("0x01", MarketRpcLimits.BLOCK_NUMBER_MAX_BITS));
    }
}
