package dev.stocktokendesk.chain;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class ChainIdFormatTest {
    @Test
    void acceptsPositiveChainIdsOnly() {
        assertFalse(ChainIdFormat.isValid(0));
        assertFalse(ChainIdFormat.isValid(-1));
        assertTrue(ChainIdFormat.isValid(1));
        assertTrue(ChainIdFormat.isValid(4663));
    }
}
