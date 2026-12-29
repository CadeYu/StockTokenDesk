package dev.stocktokendesk.chain;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class BlockNumberFormatTest {
    @Test
    void movesAcrossAdjacentBlockHeights() {
        assertEquals(101L, BlockNumberFormat.after(100L));
        assertEquals(99L, BlockNumberFormat.before(100L));
        assertEquals(-1L, BlockNumberFormat.before(BlockNumberFormat.MIN_BLOCK_NUMBER));
    }

    @Test
    void recognizesOnlyTheReservedUnboundedEnd() {
        assertTrue(BlockNumberFormat.isUnbounded(BlockNumberFormat.UNBOUNDED_BLOCK));
        assertFalse(BlockNumberFormat.isUnbounded(BlockNumberFormat.before(BlockNumberFormat.UNBOUNDED_BLOCK)));
    }

    @Test
    void acceptsGenesisAndLaterBlockNumbersOnly() {
        assertTrue(BlockNumberFormat.isValid(BlockNumberFormat.MIN_BLOCK_NUMBER));
        assertTrue(BlockNumberFormat.isValid(1L));
        assertFalse(BlockNumberFormat.isValid(-1L));
    }
}
