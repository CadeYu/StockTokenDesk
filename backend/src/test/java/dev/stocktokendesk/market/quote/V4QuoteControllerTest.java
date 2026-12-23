package dev.stocktokendesk.market.quote;

import java.math.BigInteger;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;
import static org.junit.jupiter.api.Assertions.*;

class V4QuoteControllerTest {
    private final V4QuoteController api = new V4QuoteController(new V4QuoteService(null));

    @Test void validatesPoolIdAndUint128BeforeRpc() {
        String max = BigInteger.ONE.shiftLeft(128).subtract(BigInteger.ONE).toString();
        assertEquals(503, status(V4Quoter.POOL_ID, max));
        assertEquals(400, status(V4Quoter.POOL_ID, BigInteger.ONE.shiftLeft(128).toString()));
        assertEquals(400, status(V3Quoter.POOL, "1"));
        assertEquals(404, status("0x" + "0".repeat(64), "1"));
    }

    @Test void hookedPoolIsVisibleButCannotRequestAQuote() {
        VerifiedRoute hooked = VerifiedRoutes.REGISTRY.forStock(4663, V3Quoter.RBLX).stream()
                .filter(route -> !route.quoteSupported()).findFirst().orElseThrow();
        assertEquals(422, status(hooked.poolId(), "1"));
    }

    private int status(String poolId, String raw) {
        return assertThrows(ResponseStatusException.class, () -> api.quote(4663, poolId,
                QuoteTerms.Direction.SELL, raw, 0)).getStatusCode().value();
    }
}
