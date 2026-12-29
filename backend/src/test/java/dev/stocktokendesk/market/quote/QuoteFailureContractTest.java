package dev.stocktokendesk.market.quote;

import static dev.stocktokendesk.market.quote.QuoteFixtures.CHAIN_ID;
import static dev.stocktokendesk.market.quote.QuoteFixtures.V3_POOL;
import static dev.stocktokendesk.market.quote.QuoteFixtures.V4_POOL;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import dev.stocktokendesk.api.ApiFailure;
import java.math.BigInteger;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;

class QuoteFailureContractTest {
    private final V4QuoteService quotes = new V4QuoteService(null);

    @Test
    void distinguishesMalformedAndOverflowingAmountsBeforeCallingRpc() {
        assertFailure(400, "INVALID_AMOUNT", "quote.amount.invalid", () -> quote("0", 0));
        assertFailure(400, "INVALID_AMOUNT", "quote.amount.out_of_range",
                () -> quote(BigInteger.ONE.shiftLeft(128).toString(), 0));
        assertFailure(400, "INVALID_SLIPPAGE", "quote.slippage.invalid", () -> quote("0", 10_000));
        assertFailure(503, "QUOTE_RPC_NOT_CONFIGURED", "v4.rpc.not_configured", () -> quote("1", 0));
    }

    @Test
    void distinguishesInvalidRoutesFromUnknownPools() {
        assertFailure(400, "INVALID_TOKEN", "route.token.invalid",
                () -> new QuoteRoutesService(false, false).routes(CHAIN_ID, "invalid"));
        assertFailure(400, "UNSUPPORTED_PROTOCOL", "route.protocol.unsupported",
                () -> VerifiedRoutes.REGISTRY.forPool(CHAIN_ID, "unknown", V3_POOL));
        assertFailure(400, "INVALID_POOL", "route.pool.invalid",
                () -> VerifiedRoutes.REGISTRY.forPool(CHAIN_ID, "v4", V3_POOL));
        assertFailure(404, "UNSUPPORTED_POOL", "route.pool.unsupported",
                () -> VerifiedRoutes.REGISTRY.forPool(CHAIN_ID, "v4", "0x" + "0".repeat(64)));
    }

    private void quote(String amount, int slippage) {
        quotes.quote(CHAIN_ID, V4_POOL, QuoteTerms.Direction.SELL, amount, slippage);
    }

    private static void assertFailure(int status, String code, String diagnostic, Executable request) {
        ApiFailure failure = assertThrows(ApiFailure.class, request);
        assertEquals(status, failure.getStatusCode().value());
        assertEquals(code, failure.code());
        assertEquals(diagnostic, failure.diagnostic());
    }
}
