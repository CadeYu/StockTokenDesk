package dev.stocktokendesk.market.execution;

import dev.stocktokendesk.market.quote.UniswapProtocol;
import dev.stocktokendesk.market.quote.QuoteFixtures;
import dev.stocktokendesk.AnvilChain;
import dev.stocktokendesk.market.quote.VerifiedRoute;
import java.io.InputStream;
import java.util.List;
import org.springframework.web.server.ResponseStatusException;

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
        try (InputStream input = VerifiedRoutesTest.class.getResourceAsStream("/trading/verified-routes.json")) {
            return (ArrayNode) MarketRpc.JSON.readTree(input);
        }
    }

    private static VerifiedRoutes load(ArrayNode records) throws IOException {
        return new VerifiedRoutes(new ByteArrayInputStream(MarketRpc.JSON.writeValueAsBytes(records)));
    }

    @Test void catalogPreviewCannotPrepareAnExecutionPlan() {
        VerifiedRoute nvda = VerifiedRoutes.REGISTRY.forStock(4663, "0xd0601ce157db5bdc3162bbac2a2c8af5320d9eec").getFirst();
        ExecutionPlans.Request request = new ExecutionPlans.Request("v3", nvda.poolId(),
                dev.stocktokendesk.market.quote.QuoteTerms.Direction.BUY, "1000000", 50, STOCK);
        ResponseStatusException rejected = assertThrows(org.springframework.web.server.ResponseStatusException.class,
                () -> ExecutionPlans.build(request, new dev.stocktokendesk.market.quote.QuoteServiceRegistry(java.util.Map.of()), null, 4663, new QuoteExecutionPolicy(60, 10)));
        assertEquals(404, rejected.getStatusCode().value());
    }

    @Test void unreviewedPoolsOfReviewedStockCannotPrepareExecutionPlans() {
        List<VerifiedRoute> reviewed = VerifiedRoutes.EXECUTION.forStock(4663, QuoteFixtures.RBLX);
        List<VerifiedRoute> unreviewed = new java.util.ArrayList<>();
        for (VerifiedRoute route : VerifiedRoutes.REGISTRY.forStock(4663, QuoteFixtures.RBLX)) {
            if (!reviewed.contains(route)) {
                unreviewed.add(route);
            }
        }
        assertFalse(unreviewed.isEmpty());
        for (VerifiedRoute route : unreviewed) {
            ExecutionPlans.Request request = new ExecutionPlans.Request(route.protocol().wireName(), route.poolId(),
                    dev.stocktokendesk.market.quote.QuoteTerms.Direction.BUY, "1000000", 50, STOCK);
            ResponseStatusException rejected = assertThrows(ResponseStatusException.class,
                    () -> ExecutionPlans.build(request, new dev.stocktokendesk.market.quote.QuoteServiceRegistry(java.util.Map.of()), null, 4663, new QuoteExecutionPolicy(60, 10)));
            assertEquals(404, rejected.getStatusCode().value());
        }
    }

    @Test void secondStockSelectsItsOwnFeeAndEncodesBothSwapDirections() throws IOException {
        ArrayNode rows = records();
        String key = "%064x%024x%s%064x%064x%064x".formatted(1, 0, QuoteFixtures.USDG.substring(2), 500, 10, 0);
        HexFormat hex = HexFormat.of();
        String id = "0x" + hex.formatHex(new Keccak.Digest256().digest(hex.parseHex(key)));
        for (String protocol : new String[]{"v3", "v4"}) {
            ObjectNode row = ((ObjectNode) rows.get(protocol.equals("v3") ? 0 : 1)).deepCopy();
            ((ObjectNode) row.get("stock")).put("address", STOCK).put("symbol", "TEST");
            row.put("feePips", 500).put("poolId", protocol.equals("v3") ? PAIR : id);
            if (protocol.equals("v4")) row.put("tickSpacing", 10);
            rows.add(row);
        }
        VerifiedRoutes registry = load(rows);
        List<VerifiedRoute> routes = registry.forStock(4663, STOCK);
        assertEquals(2, routes.size());
        assertEquals(routes.get(0), registry.forPool(4663, "v3", PAIR));
        assertEquals(routes.get(1), registry.forPool(4663, "v4", id));
        for (boolean buy : new boolean[]{true, false}) {
            RouterCall.Transaction v3 = RouterCall.swap(AnvilChain.LOCAL_ID, routes.get(0), buy, PAIR, "42", "3", 100);
            String in = buy ? QuoteFixtures.USDG : STOCK, out = buy ? STOCK : QuoteFixtures.USDG;
            assertEquals(v3.to(), RouterCall.spender(routes.get(0).protocol()));
            assertTrue(v3.data().contains("04e45aaf%024x%s%024x%s%064x".formatted(0, in.substring(2), 0, out.substring(2), 500)));
            RouterCall.Transaction v4 = RouterCall.swap(AnvilChain.LOCAL_ID, routes.get(1), buy, PAIR, "42", "3", 100);
            assertEquals(dev.stocktokendesk.market.quote.UniswapProtocol.PERMIT2_ADDRESS, RouterCall.spender(routes.get(1).protocol()));
            assertTrue(v4.data().contains(key + "%064x%064x%064x".formatted(buy ? 0 : 1, 42, 3)));
        }
    }

    @Test void rejectsMismatchedIdentityBeforeOfferingTheRoute() throws IOException {
        for (String field : new String[]{"poolId", "feePips", "tickSpacing", "hooks"}) {
            ArrayNode rows = records();
            ObjectNode v4 = (ObjectNode) rows.get(1);
            switch (field) {
                case "poolId" -> v4.put(field, "0x" + "ff".repeat(32));
                case "feePips" -> v4.put(field, 500);
                case "tickSpacing" -> v4.put(field, 10);
                case "hooks" -> v4.put(field, PAIR);
            }
            assertThrows(IOException.class, () -> load(rows), field);
        }
        ArrayNode rows = records();
        rows.add(rows.get(0));
        assertThrows(IllegalArgumentException.class, () -> load(rows));
    }
}
