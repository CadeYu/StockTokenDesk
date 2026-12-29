package dev.stocktokendesk.market.execution;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import dev.stocktokendesk.AnvilChain;
import dev.stocktokendesk.RobinhoodChain;
import dev.stocktokendesk.market.quote.VerifiedRoute;
import dev.stocktokendesk.market.quote.VerifiedRoutes;
import java.io.IOException;
import java.io.InputStream;
import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;

class RouterCallTest {
    @Test
    void accountsForMultiwordStaticArgumentsAndPaddedTails() {
        String key = "ab".repeat(64);
        String payload = "12".repeat(33);
        String expected = key + "%064x%064x%064x".formatted(128, 224, 33)
                + payload + "00".repeat(31) + "00".repeat(32);
        assertEquals(expected, RouterAbi.tuple(RouterAbi.fixed(key), RouterAbi.bytes(payload), RouterAbi.bytes("")));
        assertThrows(IllegalArgumentException.class, () -> RouterAbi.bytes("a"));
        assertThrows(IllegalArgumentException.class, () -> RouterAbi.fixed("ff"));
    }

    @Test
    void matchesWalletCalldataByteForByteInBothDirections() throws IOException {
        try (InputStream input = getClass().getResourceAsStream("/market/router-calldata.json")) {
            assertNotNull(input);
            JsonNode sample = new ObjectMapper().readTree(input);
            Set<String> covered = new HashSet<>();
            for (JsonNode row : sample.path("rows")) {
                String protocol = row.path("protocol").asText();
                boolean buy = row.path("buy").asBoolean();
                String scenario = protocol + (buy ? " buy" : " sell");
                VerifiedRoute route = VerifiedRoutes.EXECUTION.forPool(RobinhoodChain.MAINNET_ID,
                        protocol, row.path("pool").asText());
                RouterCall.Transaction transaction = RouterCall.swap(AnvilChain.LOCAL_ID, route, buy,
                        sample.path("owner").asText(), sample.path("amount").asText(),
                        sample.path("minimum").asText(), sample.path("deadline").asLong());
                assertEquals(row.path("data").asText(), transaction.data(), scenario);
                covered.add(scenario);
            }
            assertEquals(Set.of("v3 buy", "v3 sell", "v4 buy", "v4 sell"), covered);
        }
    }
}
