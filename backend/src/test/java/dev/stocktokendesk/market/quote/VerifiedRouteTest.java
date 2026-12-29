package dev.stocktokendesk.market.quote;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class VerifiedRouteTest {
    @Test
    void derivesSettlementTokenPositionFromCanonicalAssetOrdering() {
        VerifiedRoute settlementFirst = new VerifiedRoute(
                4663,
                UniswapProtocol.V3,
                "0x0000000000000000000000000000000000000001",
                new QuoteTerms.Asset("0x0000000000000000000000000000000000000002", "STOCK", 18),
                new QuoteTerms.Asset("0x0000000000000000000000000000000000000001", "USDG", 6),
                500,
                null,
                null);
        VerifiedRoute stockFirst = new VerifiedRoute(
                4663,
                UniswapProtocol.V3,
                "0x0000000000000000000000000000000000000002",
                new QuoteTerms.Asset("0x0000000000000000000000000000000000000001", "STOCK", 18),
                new QuoteTerms.Asset("0x0000000000000000000000000000000000000002", "USDG", 6),
                500,
                null,
                null);

        assertTrue(settlementFirst.settlementTokenIsToken0());
        assertFalse(stockFirst.settlementTokenIsToken0());
    }
}
