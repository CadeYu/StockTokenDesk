package dev.stocktokendesk.market.quote;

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
            assertEquals(fork, routes.routes(V3Quoter.CHAIN_ID, V3Quoter.RBLX).localFork());
            assertFalse(routes.routes(1, V3Quoter.RBLX).mainnetExecution());
            JsonNode book = MarketRpc.JSON.valueToTree(routes.routes(V3Quoter.CHAIN_ID, V3Quoter.RBLX));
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
        assertEquals(4L, book.routes().stream().filter(r -> r.protocol().equals("v3")).count());
        assertEquals(51L, book.routes().stream().filter(QuoteRoutesService.Route::quoteSupported).count());
        assertEquals(59L, book.routes().stream().filter(r -> r.feePips() == 8388608).count());
        assertFalse(book.routes().stream().anyMatch(QuoteRoutesService.Route::executionReviewed));
        assertFalse(book.mainnetExecution());
        assertFalse(book.localFork());
    }

    @Test void listsDiscoveredPoolsWithoutInheritingTokenExecutionPermission() {
        QuoteRoutesController controller = new QuoteRoutesController(new QuoteRoutesService(false, true));
        QuoteRoutesService.Routes book = controller.routes(V3Quoter.CHAIN_ID, V3Quoter.RBLX);
        assertEquals(V3Quoter.POOL, book.routes().getFirst().poolId());
        assertEquals(java.util.List.of(V3Quoter.POOL, V4Quoter.POOL_ID), book.routes().stream()
                .filter(QuoteRoutesService.Route::executionReviewed).map(QuoteRoutesService.Route::poolId).toList());
        assertTrue(book.routes().stream().anyMatch(r -> r.quoteSupported() && !r.executionReviewed()));
        for (QuoteRoutesService.Route route : book.routes()) {
            assertEquals(route.protocol().equals("v3") ? V3Quoter.QUOTER : V4Quoter.QUOTER, route.quoter());
        }
        String hookedPool = "0x12d4c9006f5547c66a1fe8735f0d0a146f46e1b53f443cbef9813b8a6eaff9af";
        QuoteRoutesService.Route hooked = book.routes().stream().filter(r -> r.poolId().equals(hookedPool))
                .findFirst().orElseThrow();
        assertEquals(8388608, hooked.feePips());
        assertNotEquals(V4Quoter.HOOKS, hooked.hooks());
        assertFalse(hooked.quoteSupported());
        assertFalse(hooked.executionReviewed());
        assertTrue(book.metadata().cutoffBlock() >= 132063868L);
        assertTrue(book.metadata().cutoffBlockHash().matches("0x[0-9a-f]{64}"));
        assertNotNull(java.time.OffsetDateTime.parse(book.metadata().cutoffTime()));
        assertTrue(controller.routes(1, V3Quoter.RBLX).routes().isEmpty());
        assertNull(controller.routes(1, V3Quoter.RBLX).metadata());
        assertTrue(controller.routes(V3Quoter.CHAIN_ID, V3Quoter.USDG).routes().isEmpty());
    }
}
