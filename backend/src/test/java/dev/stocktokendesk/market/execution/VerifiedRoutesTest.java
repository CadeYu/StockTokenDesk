package dev.stocktokendesk.market.execution;

import dev.stocktokendesk.market.quote.VerifiedRoutes;
import dev.stocktokendesk.market.quote.V3Quoter;
import dev.stocktokendesk.market.rpc.MarketRpc;

import static org.junit.jupiter.api.Assertions.*;

import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.HexFormat;
import org.bouncycastle.jcajce.provider.digest.Keccak;
import org.junit.jupiter.api.Test;

class VerifiedRoutesTest {
    private static final String STOCK = "0x0000000000000000000000000000000000000001";
    private static final String PAIR = "0x0000000000000000000000000000000000000002";

    private static ArrayNode records() throws IOException {
        try (var input = VerifiedRoutesTest.class.getResourceAsStream("/trading/verified-routes.json")) {
            return (ArrayNode) MarketRpc.JSON.readTree(input);
        }
    }

    private static VerifiedRoutes load(ArrayNode records) throws IOException {
        return new VerifiedRoutes(new ByteArrayInputStream(MarketRpc.JSON.writeValueAsBytes(records)));
    }

    @Test void secondStockSelectsItsOwnFeeAndEncodesBothSwapDirections() throws IOException {
        var rows = records();
        String key = "%064x%024x%s%064x%064x%064x".formatted(1, 0, V3Quoter.USDG.substring(2), 500, 10, 0);
        var hex = HexFormat.of();
        String id = "0x" + hex.formatHex(new Keccak.Digest256().digest(hex.parseHex(key)));
        for (String protocol : new String[]{"v3", "v4"}) {
            var row = ((ObjectNode) rows.get(protocol.equals("v3") ? 0 : 1)).deepCopy();
            ((ObjectNode) row.get("stock")).put("address", STOCK).put("symbol", "TEST");
            row.put("feePips", 500).put("poolId", protocol.equals("v3") ? PAIR : id);
            if (protocol.equals("v4")) row.put("tickSpacing", 10);
            rows.add(row);
        }
        var registry = load(rows);
        var routes = registry.forStock(4663, STOCK);
        assertEquals(2, routes.size());
        assertEquals(routes.get(0), registry.forPool(4663, "v3", PAIR));
        assertEquals(routes.get(1), registry.forPool(4663, "v4", id));
        for (boolean buy : new boolean[]{true, false}) {
            var v3 = RouterCall.swap(31337, routes.get(0), buy, PAIR, "42", "3", 100);
            String in = buy ? V3Quoter.USDG : STOCK, out = buy ? STOCK : V3Quoter.USDG;
            assertTrue(v3.data().contains("04e45aaf%024x%s%024x%s%064x".formatted(0, in.substring(2), 0, out.substring(2), 500)));
            var v4 = RouterCall.swap(31337, routes.get(1), buy, PAIR, "42", "3", 100);
            assertTrue(v4.data().contains(key + "%064x%064x%064x".formatted(buy ? 0 : 1, 42, 3)));
        }
    }

    @Test void rejectsMismatchedIdentityBeforeOfferingTheRoute() throws IOException {
        for (String field : new String[]{"poolId", "feePips", "tickSpacing", "hooks"}) {
            var rows = records();
            var v4 = (ObjectNode) rows.get(1);
            switch (field) {
                case "poolId" -> v4.put(field, "0x" + "ff".repeat(32));
                case "feePips" -> v4.put(field, 500);
                case "tickSpacing" -> v4.put(field, 10);
                case "hooks" -> v4.put(field, PAIR);
            }
            assertThrows(IOException.class, () -> load(rows), field);
        }
        var rows = records();
        rows.add(rows.get(0));
        assertThrows(IllegalArgumentException.class, () -> load(rows));
    }
}
