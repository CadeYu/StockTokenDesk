package dev.stocktokendesk.chain;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class BlockNumberFormatTest {
    @Test
    void acceptsGenesisAndLaterBlockNumbersOnly() {
        assertTrue(BlockNumberFormat.isValid(BlockNumberFormat.MIN_BLOCK_NUMBER));
        assertTrue(BlockNumberFormat.isValid(1L));
        assertFalse(BlockNumberFormat.isValid(-1L));
    }
}
