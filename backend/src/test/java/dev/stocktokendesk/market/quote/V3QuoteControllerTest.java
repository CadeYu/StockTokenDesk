package dev.stocktokendesk.market.quote;

import dev.stocktokendesk.market.quote.QuoteFixtures;
import java.math.BigInteger;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;
import static org.junit.jupiter.api.Assertions.*;

class V3QuoteControllerTest {
    private final V3QuoteController api = new V3QuoteController(new V3QuoteService(null));

    @Test void invalidIntentIsRejectedBeforeOpeningAnRpcConnection() {
        for (String input : new String[]{"0", "-1", "01", "1e18", "0.5", BigInteger.ONE.shiftLeft(255).toString()}) {
            assertEquals(400, failure(QuoteFixtures.V3_POOL, input, 50));
        }
        assertEquals(400, failure(QuoteFixtures.V3_POOL, "1", 10_000));
        assertEquals(404, failure("0x" + "0".repeat(40), "1", 50));
        assertEquals(503, failure(QuoteFixtures.V3_POOL, "9007199254740993", 0));
    }

    @Test void minimumOutputUsesRawIntegerUnitsInBothDirections() {
        BigInteger expected = new BigInteger("1643513297310971270");
        assertEquals(new BigInteger("1635295730824416413"), QuoteTerms.minimumOutput(expected, 50));
        assertEquals(expected, QuoteTerms.minimumOutput(expected, 0));
        assertEquals(BigInteger.ZERO, QuoteTerms.minimumOutput(BigInteger.ONE, 1));
    }

    private int failure(String pool, String amount, int slippage) {
        return assertThrows(ResponseStatusException.class, () -> api.quote(QuoteFixtures.CHAIN_ID, pool,
                QuoteTerms.Direction.BUY, amount, slippage)).getStatusCode().value();
    }
}
