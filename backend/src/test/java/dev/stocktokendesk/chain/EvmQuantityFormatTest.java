package dev.stocktokendesk.chain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

class EvmQuantityFormatTest {
    @Test
    void encodesNonNegativeQuantitiesAndSharesZeroConstant() {
        assertEquals("0x0", EvmQuantityFormat.ZERO_QUANTITY);
        assertEquals("0x0", EvmQuantityFormat.encode(0));
        assertEquals("0x2a", EvmQuantityFormat.encode(42));
    }

    @Test
    void rejectsNegativeQuantities() {
        assertThrows(IllegalArgumentException.class, () -> EvmQuantityFormat.encode(-1));
    }
}
