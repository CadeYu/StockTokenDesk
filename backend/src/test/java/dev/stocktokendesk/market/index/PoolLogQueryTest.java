package dev.stocktokendesk.market.index;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

class PoolLogQueryTest {
    private static final String POOL = "0x0000000000000000000000000000000000000001";
    private static final String TOKEN = "0x0000000000000000000000000000000000000002";

    @Test
    void acceptsZeroAsTheFirstScannableBlock() {
        assertDoesNotThrow(() -> new PoolLogQuery(4663, PoolProtocol.V3, POOL, TOKEN, false, 0L, 0L));
    }

    @Test
    void rejectsNegativeStartBlock() {
        assertThrows(IllegalArgumentException.class,
                () -> new PoolLogQuery(4663, PoolProtocol.V3, POOL, TOKEN, false, -1L, 0L));
    }
}
