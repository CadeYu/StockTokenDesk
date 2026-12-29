package dev.stocktokendesk.market.execution;

import dev.stocktokendesk.market.quote.QuoteFixtures;
import dev.stocktokendesk.AnvilChain;
import java.time.Clock;
import org.springframework.http.ResponseEntity;

import dev.stocktokendesk.market.quote.QuoteTerms;
import dev.stocktokendesk.market.quote.V3QuoteService;
import dev.stocktokendesk.market.quote.V3Quoter;
import dev.stocktokendesk.market.quote.V3QuoterTest;
import dev.stocktokendesk.market.quote.V4QuoteService;
import dev.stocktokendesk.market.quote.V4Quoter;
import dev.stocktokendesk.market.rpc.MarketRpc;

import static org.junit.jupiter.api.Assertions.*;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import dev.stocktokendesk.api.ApiFailure;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.file.Path;
import java.time.Instant;
import java.time.InstantSource;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.Optional;
import org.springframework.web.reactive.function.client.WebClient;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.core.env.MapPropertySource;
import org.springframework.core.env.StandardEnvironment;
import org.springframework.web.server.ResponseStatusException;

class MainnetExecutionControllerTest {
    static final String ACCOUNT = "0x" + "ab".repeat(20);
    static final long START = 1000;
    static final int TTL = 10;
    final AtomicLong now = new AtomicLong(START);
    final AtomicLong checks = new AtomicLong();
    final MainnetExecutionService.Wallet wallet = new MainnetExecutionService.Wallet(4663, ACCOUNT);
    final ExecutionPlans.Request request = new ExecutionPlans.Request("v3", QuoteFixtures.V3_POOL, QuoteTerms.Direction.BUY,
            "100000000", 50, ACCOUNT);
    final ObjectNode decision = MarketRpc.JSON.createObjectNode().put("chainId", 4663).put("account", ACCOUNT)
            .put("eligible", true).put("expiresAt", START + TTL);
    HttpServer server;
    MainnetExecutionController api;
    volatile long headLag;
    volatile long headTime = START;
    volatile boolean reorg;

    @BeforeEach void setup() throws IOException {
        JsonNode sample = MarketRpc.JSON.readTree(Path.of("../docs/project/snapshots/2026-12-07-rblx-usdg-routes.json").toFile());
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            try (exchange) {
                if (exchange.getRequestHeaders().containsKey("Cache-Control")) {
                    exchange.sendResponseHeaders(400, -1);
                    return;
                }
                JsonNode req = MarketRpc.JSON.readTree(exchange.getRequestBody());
                ObjectNode reply = MarketRpc.JSON.createObjectNode().put("jsonrpc", "2.0");
                reply.set("id", req.get("id"));
                V3QuoterTest.recordedResponse(sample, req, reply);
                if (req.path("method").asText().equals("eth_getBlockByNumber")) {
                    boolean latest = req.at("/params/0").asText().equals("latest");
                    ObjectNode result = reply.putObject("result");
                    result.put("timestamp", "0x" + Long.toHexString(latest ? headTime : START));
                    result.put("number", "0x" + Long.toHexString(sample.get("blockNumber").longValue() + (latest ? headLag : 0)));
                    result.put("hash", reorg ? "0x" + "12".repeat(32) : sample.get("blockHash").asText());
                }
                byte[] data = MarketRpc.JSON.writeValueAsBytes(reply);
                exchange.sendResponseHeaders(200, data.length);
                exchange.getResponseBody().write(data);
            }
        });
        server.start();
        URI uri = URI.create("http://127.0.0.1:" + server.getAddress().getPort());
        Clock clock = ((InstantSource) () -> Instant.ofEpochSecond(now.get())).withZone(ZoneOffset.UTC);
        api = new MainnetExecutionController(new MainnetExecutionService(new dev.stocktokendesk.market.quote.QuoteServiceRegistry(
                new V3QuoteService(new V3Quoter(uri)), new V4QuoteService(new V4Quoter(uri))),
                new QuoteExecutionPolicy(TTL, 2), new MarketRpc(uri), (account, deadline) -> {
                    checks.incrementAndGet();
                    RemoteAccountEligibility.validate(decision, account, deadline);
                }, clock));
    }

    @AfterEach void stop() { server.stop(0); }

    @Test void browserGetsFlatPlanAndMustRecheckQualificationAfterEachApproval() {
        ResponseEntity<MainnetExecutionService.Issued> response = api.issue(request);
        MainnetExecutionService.Issued issued = response.getBody();
        JsonNode json = MarketRpc.JSON.copy().findAndRegisterModules().valueToTree(issued);
        assertEquals("V3_EXACT_INPUT_PREVIEW", json.at("/quote/kind").asText());
        assertEquals(4663, json.path("signingChainId").asInt());
        assertEquals("0x1237", json.at("/transaction/chainId").asText());
        assertEquals(ACCOUNT, json.at("/transaction/from").asText());
        assertEquals(START + TTL, json.path("deadline").asLong());
        assertEquals("no-store", response.getHeaders().getCacheControl());
        assertEquals(204, api.recheck(issued.planId(), wallet).getStatusCode().value());
        decision.put("eligible", false);
        status(403, () -> api.recheck(issued.planId(), wallet));
        status(403, () -> api.issue(request));
        assertEquals(4, checks.get());
    }

    @Test void recheckBindsWalletChainCanonicalBlockAndInclusiveLagLimit() {
        String id = api.issue(request).getBody().planId();
        status(409, () -> api.recheck("unknown", wallet));
        status(409, () -> api.recheck(id, new MainnetExecutionService.Wallet(AnvilChain.LOCAL_ID, ACCOUNT)));
        status(409, () -> api.recheck(id, new MainnetExecutionService.Wallet(4663, QuoteFixtures.V3_POOL)));
        headLag = 2;
        assertEquals(204, api.recheck(id, wallet).getStatusCode().value());
        headLag++;
        status(409, () -> api.recheck(id, wallet));
        headLag = 0;
        reorg = true;
        status(409, () -> api.recheck(id, wallet));
    }

    @Test void serverClockBlocksStalledHeadsFutureHeadsAndExactExpiry() {
        String id = api.issue(request).getBody().planId();
        headTime = START + 1;
        status(409, () -> api.recheck(id, wallet));
        headTime = START;
        now.set(START + TTL - 1);
        assertEquals(204, api.recheck(id, wallet).getStatusCode().value());
        now.incrementAndGet();
        status(409, () -> api.recheck(id, wallet));
        status(409, () -> api.issue(request));
        now.incrementAndGet();
        status(409, () -> api.issue(request));
    }

    @Test void eligibilityMustCoverEntirePlanAndMatchWalletAndChainExactly() {
        String id = api.issue(request).getBody().planId();
        decision.put("expiresAt", START + TTL - 1);
        status(503, () -> api.recheck(id, wallet));
        status(503, () -> api.issue(request));
        decision.put("expiresAt", START + TTL).put("account", QuoteFixtures.V3_POOL);
        status(503, () -> api.issue(request));
        decision.put("account", ACCOUNT).put("chainId", AnvilChain.LOCAL_ID);
        status(503, () -> api.issue(request));
        decision.put("chainId", 4663).put("eligible", "true");
        status(503, () -> api.issue(request));
        decision.remove("eligible");
        status(503, () -> api.issue(request));
    }

    @Test void defaultAndForkProfilesNeverExposeMainnetAndMissingPolicyFailsClosed() {
        for (String[] profiles : new String[][]{{}, {"local-fork"}, {"local-fork", "mainnet-execution"}}) {
            try (AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext()) {
                context.getEnvironment().setActiveProfiles(profiles);
                context.register(MainnetExecutionController.class);
                context.refresh();
                assertTrue(context.getBeansOfType(MainnetExecutionController.class).isEmpty());
            }
        }
        StandardEnvironment env = new StandardEnvironment();
        env.getPropertySources().addFirst(new MapPropertySource("test", Map.of("ROBINHOOD_RPC_URL", "https://example.invalid",
                "MAINNET_ELIGIBILITY_URL", "https://example.invalid", "MAINNET_QUOTE_MAX_BLOCK_LAG", "0", "MAINNET_QUOTE_TTL_SECONDS", "")));
        WebClient.Builder builder = WebClient.builder();
        MarketTradingConfiguration config = new MarketTradingConfiguration();
        MainnetExecutionController disabled = new MainnetExecutionController(config.mainnetExecutionService(new dev.stocktokendesk.market.quote.QuoteServiceRegistry(java.util.Map.of()), env,
                Optional.of(config.marketRpc(env, builder)), builder));
        status(503, () -> disabled.issue(request));
        env.getPropertySources().addFirst(new MapPropertySource("insecure", Map.of("MAINNET_ELIGIBILITY_URL", "http://example.invalid")));
        assertNull(AccountEligibilityConfiguration.configured(env, builder));
    }

    @Test void externalServiceReceivesOnlyTheWalletBindingAndIsQueriedAgainBeforeSigning() throws IOException {
        AtomicLong calls = new AtomicLong();
        server.createContext("/eligibility", exchange -> {
            try (exchange) {
                long count = calls.incrementAndGet();
                JsonNode binding = MarketRpc.JSON.readTree(exchange.getRequestBody());
                ObjectNode expected = MarketRpc.JSON.createObjectNode().put("account", ACCOUNT).put("chainId", 4663);
                if (!"POST".equals(exchange.getRequestMethod()) || !expected.equals(binding)
                        || !"no-store".equals(exchange.getRequestHeaders().getFirst("Cache-Control"))
                        || !"inherited".equals(exchange.getRequestHeaders().getFirst("X-Test-Client"))) {
                    exchange.sendResponseHeaders(400, -1);
                    return;
                }
                byte[] body = MarketRpc.JSON.writeValueAsBytes(decision.deepCopy().put("eligible", count == 1));
                exchange.sendResponseHeaders(count <= 2 ? 200 : 201, body.length);
                exchange.getResponseBody().write(body);
            }
        });
        URI endpoint = URI.create("http://127.0.0.1:" + server.getAddress().getPort());
        WebClient.Builder builder = WebClient.builder().defaultHeader("X-Test-Client", "inherited");
        AccountEligibility service = AccountEligibilityConfiguration.remote(endpoint.resolve("/eligibility"), builder);
        new MarketRpc(builder, endpoint, 4663).verifyChain();
        service.require(ACCOUNT, START + TTL);
        status(403, () -> service.require(ACCOUNT, START + TTL));
        assertThrows(IOException.class, () -> service.require(ACCOUNT, START + TTL));
        assertEquals(3, calls.get());
    }

    @Test void recordsBoundedEligibilityAndExecutionCauses() {
        String id = api.issue(request).getBody().planId();
        decision.put("account", "provider secret");
        ApiFailure eligibility = assertThrows(ApiFailure.class, () -> api.recheck(id, wallet));
        assertEquals("ELIGIBILITY_UNAVAILABLE", eligibility.code());
        assertEquals("eligibility.decision.account_mismatch", eligibility.diagnostic());
        decision.put("account", ACCOUNT);
        reorg = true;
        ApiFailure conflict = assertThrows(ApiFailure.class, () -> api.recheck(id, wallet));
        assertEquals("MAINNET_PLAN_CONFLICT", conflict.code());
        assertEquals("execution.recheck.anchor_changed", conflict.diagnostic());
    }

    private static void status(int expected, Executable action) {
        assertEquals(expected, assertThrows(ResponseStatusException.class, action).getStatusCode().value());
    }
}
