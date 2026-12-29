package dev.stocktokendesk.market.poolindex;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class PoolBlockBoundariesTest {
    @Test
    void movesAcrossAdjacentBlockHeights() {
        assertEquals(101L, PoolBlockBoundaries.after(100L));
        assertEquals(99L, PoolBlockBoundaries.before(100L));
        assertEquals(-1L, PoolBlockBoundaries.before(0L));
    }

    @Test
    void recognizesOnlyTheReservedUnboundedEnd() {
        assertTrue(PoolBlockBoundaries.isUnbounded(PoolBlockBoundaries.UNBOUNDED_BLOCK));
        assertFalse(PoolBlockBoundaries.isUnbounded(PoolBlockBoundaries.before(PoolBlockBoundaries.UNBOUNDED_BLOCK)));
    }
}
