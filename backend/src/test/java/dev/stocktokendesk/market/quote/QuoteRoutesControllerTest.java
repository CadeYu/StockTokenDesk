package dev.stocktokendesk.market.quote;

import dev.stocktokendesk.market.quote.QuoteFixtures;
import com.fasterxml.jackson.databind.JsonNode;
import java.util.HashMap;
import java.util.Map;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.web.reactive.function.client.WebClient;

import dev.stocktokendesk.market.execution.ForkExecutionController;
import dev.stocktokendesk.market.execution.MainnetExecutionController;
import dev.stocktokendesk.market.execution.MarketTradingConfiguration;
import dev.stocktokendesk.market.rpc.MarketRpc;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class QuoteRoutesControllerTest {
    @Test void browserCapabilityRequiresSupportedRouteProfileAndEveryProductionSetting() {
        Map<String,Object> valid = java.util.Map.<String, Object>of("ROBINHOOD_RPC_URL", "https://rpc.invalid",
                "MAINNET_ELIGIBILITY_URL", "https://eligibility.invalid", "MAINNET_QUOTE_TTL_SECONDS", "30",
                "MAINNET_QUOTE_MAX_BLOCK_LAG", "0");
        assertTrue(capability(valid, "mainnet-execution"));
        assertFalse(capability(valid));
        assertFalse(capability(valid, "local-fork"));
        assertFalse(capability(valid, "mainnet-execution", "local-fork"));
        for (String key : valid.keySet()) {
            HashMap<String,Object> missing = new java.util.HashMap<>(valid);
            missing.put(key, "");
            assertFalse(capability(missing, "mainnet-execution"), key);
            missing.put(key, "invalid");
            assertFalse(capability(missing, "mainnet-execution"), key);
        }
    }

    private static boolean capability(java.util.Map<String, Object> config, String... profiles) {
        try (AnnotationConfigApplicationContext ctx = new org.springframework.context.annotation.AnnotationConfigApplicationContext()) {
            ctx.getEnvironment().setActiveProfiles(profiles);
            ctx.getEnvironment().getPropertySources().addFirst(new org.springframework.core.env.MapPropertySource("test", config));
            ctx.getEnvironment().getPropertySources().addLast(new org.springframework.core.env.MapPropertySource("fork", java.util.Map.of(
                    "FORK_RPC_URL", "http://127.0.0.1:8545", "FORK_QUOTE_TTL_SECONDS", "30", "FORK_QUOTE_MAX_BLOCK_LAG", "0")));
            ctx.registerBean(WebClient.Builder.class, WebClient::builder);
            ctx.register(MarketTradingConfiguration.class, MainnetExecutionController.class, ForkExecutionController.class, QuoteRoutesController.class);
            ctx.refresh();
            boolean fork = java.util.Arrays.asList(profiles).contains("local-fork");
            assertEquals(fork, !ctx.getBeansOfType(ForkExecutionController.class).isEmpty());
            assertEquals(!fork && java.util.Arrays.asList(profiles).contains("mainnet-execution"),
                    !ctx.getBeansOfType(MainnetExecutionController.class).isEmpty());
            QuoteRoutesController routes = ctx.getBean(QuoteRoutesController.class);
            assertEquals(fork, routes.routes(QuoteFixtures.CHAIN_ID, QuoteFixtures.RBLX).localFork());
            assertFalse(routes.routes(1, QuoteFixtures.RBLX).mainnetExecution());
            JsonNode book = MarketRpc.JSON.valueToTree(routes.routes(QuoteFixtures.CHAIN_ID, QuoteFixtures.RBLX));
            assertTrue(book.path("mainnetExecution").isBoolean());
            return book.get("mainnetExecution").booleanValue();
        }
    }

    @Test void appleTapeIncludesAllPoolsThroughTheCapturedCutoff() {
        QuoteRoutesService.Routes book = new QuoteRoutesService(true, true)
                .routes(4663, "0xaf3d76f1834a1d425780943c99ea8a608f8a93f9");
        assertEquals("AAPL", book.stock().symbol());
        assertEquals(VerifiedRoutes.metadata(), book.metadata());
        assertEquals(144, book.routes().size());
        int v3Count = 0;
        int quoteSupportedCount = 0;
        int dynamicFeeCount = 0;
        boolean executionReviewed = false;
        for (QuoteRoutesService.Route route : book.routes()) {
            if (route.protocol().equals("v3")) v3Count++;
            if (route.quoteSupported()) quoteSupportedCount++;
            if (route.feePips() == 8388608) dynamicFeeCount++;
            if (route.executionReviewed()) executionReviewed = true;
        }
        assertEquals(4, v3Count);
        assertEquals(51, quoteSupportedCount);
        assertEquals(59, dynamicFeeCount);
        assertFalse(executionReviewed);
        assertFalse(book.mainnetExecution());
        assertFalse(book.localFork());
    }

    @Test void listsDiscoveredPoolsWithoutInheritingTokenExecutionPermission() {
        QuoteRoutesController controller = new QuoteRoutesController(new QuoteRoutesService(false, true));
        QuoteRoutesService.Routes book = controller.routes(QuoteFixtures.CHAIN_ID, QuoteFixtures.RBLX);
        assertEquals(QuoteFixtures.V3_POOL, book.routes().getFirst().poolId());
        java.util.List<String> reviewedPools = new java.util.ArrayList<>();
        boolean unreviewedQuoteSupported = false;
        for (QuoteRoutesService.Route route : book.routes()) {
            if (route.executionReviewed()) reviewedPools.add(route.poolId());
            if (route.quoteSupported() && !route.executionReviewed()) unreviewedQuoteSupported = true;
        }
        assertEquals(java.util.List.of(QuoteFixtures.V3_POOL, QuoteFixtures.V4_POOL), reviewedPools);
        assertTrue(unreviewedQuoteSupported);
        for (QuoteRoutesService.Route route : book.routes()) {
            assertEquals(route.protocol().equals("v3") ? UniswapProtocol.V3.quoterAddress() : UniswapProtocol.V4.quoterAddress(), route.quoter());
        }
        String hookedPool = "0x12d4c9006f5547c66a1fe8735f0d0a146f46e1b53f443cbef9813b8a6eaff9af";
        QuoteRoutesService.Route hooked = null;
        for (QuoteRoutesService.Route route : book.routes()) {
            if (route.poolId().equals(hookedPool)) {
                hooked = route;
                break;
            }
        }
        if (hooked == null) throw new AssertionError("Expected hooked pool");
        assertEquals(8388608, hooked.feePips());
        assertNotEquals(UniswapProtocol.V4.defaultHooks(), hooked.hooks());
        assertFalse(hooked.quoteSupported());
        assertFalse(hooked.executionReviewed());
        assertTrue(book.metadata().cutoffBlock() >= 132063868L);
        assertTrue(book.metadata().cutoffBlockHash().matches("0x[0-9a-f]{64}"));
        assertNotNull(java.time.OffsetDateTime.parse(book.metadata().cutoffTime()));
        assertTrue(controller.routes(1, QuoteFixtures.RBLX).routes().isEmpty());
        assertNull(controller.routes(1, QuoteFixtures.RBLX).metadata());
        assertTrue(controller.routes(QuoteFixtures.CHAIN_ID, QuoteFixtures.USDG).routes().isEmpty());
    }
}
