package dev.stocktokendesk.market.quote;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class UniswapProtocolTest {
    @Test
    void delegatesPoolIdentityValidationToTheSharedPoolIdentityRules() {
        assertTrue(UniswapProtocol.V3.accepts("0x" + "a".repeat(40)));
        assertTrue(UniswapProtocol.V4.accepts("0x" + "b".repeat(64)));
        assertFalse(UniswapProtocol.V3.accepts("0x" + "b".repeat(64)));
        assertFalse(UniswapProtocol.V4.accepts("0x" + "a".repeat(40)));
    }
}
