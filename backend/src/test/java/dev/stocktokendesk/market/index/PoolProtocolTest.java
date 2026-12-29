package dev.stocktokendesk.market.index;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import dev.stocktokendesk.market.quote.UniswapProtocol;
import org.junit.jupiter.api.Test;

class PoolProtocolTest {
    @Test
    void mapsQuoteProtocolsToIndexerProtocols() {
        assertEquals(PoolProtocol.V3, PoolProtocol.from(UniswapProtocol.V3));
        assertEquals(PoolProtocol.V4, PoolProtocol.from(UniswapProtocol.V4));
    }

    @Test
    void rejectsMissingProtocolMappings() {
        assertThrows(IllegalArgumentException.class, () -> PoolProtocol.from(null));
    }
}
