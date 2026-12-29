package dev.stocktokendesk.market.poolindex;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.IOException;
import org.junit.jupiter.api.Test;

class PoolIndexFailuresTest {
    @Test
    void keepsPoolScanFailureMessagesInOneModule() {
        assertEquals("Invalid v3 pool identity", assertThrows(IllegalArgumentException.class,
                () -> new IndexedPool(1, "0x0000000000000000000000000000000000000001")).getMessage());
        assertEquals("Chain changed before block 42; resume the scan",
                assertThrows(IOException.class, () -> { throw PoolIndexFailures.chainChangedBefore(42); }).getMessage());
    }
}
