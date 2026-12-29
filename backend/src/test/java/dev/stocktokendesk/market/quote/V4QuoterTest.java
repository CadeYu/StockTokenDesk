package dev.stocktokendesk.market.quote;

import dev.stocktokendesk.market.quote.QuoteFixtures;
import java.util.function.UnaryOperator;

import dev.stocktokendesk.market.rpc.MarketRpc;

import dev.stocktokendesk.api.ApiFailure;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.math.BigInteger;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.function.BiConsumer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class V4QuoterTest {
    private static final ObjectMapper JSON = new ObjectMapper();
    private HttpServer server;
    private JsonNode sample;
    private V4Quoter quoter;
    private volatile BiConsumer<JsonNode, ObjectNode> edit = (request, reply) -> {};

    @BeforeEach
    void start() throws IOException {
        sample = JSON.readTree(Path.of("../docs/project/snapshots/2026-12-07-rblx-usdg-routes.json").toFile());
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            try (exchange) {
                JsonNode request = JSON.readTree(exchange.getRequestBody());
                ObjectNode reply = JSON.createObjectNode().put("jsonrpc", "2.0");
                reply.set("id", request.get("id"));
                recordedResponse(request, reply);
                edit.accept(request, reply);
                byte[] body = JSON.writeValueAsBytes(reply);
                exchange.sendResponseHeaders(200, body.length);
                exchange.getResponseBody().write(body);
            }
        });
        server.start();
        quoter = new V4Quoter(URI.create("http://127.0.0.1:" + server.getAddress().getPort()));
    }

    private void recordedResponse(JsonNode request, ObjectNode reply) throws IOException {
        JsonNode params = request.get("params");
        switch (request.path("method").asText()) {
            case "eth_chainId" -> reply.put("result", "0x1237");
            case "eth_getBlockByNumber" -> {
                if (params.equals(JSON.createArrayNode().add("latest").add(false))) {
                    reply.putObject("result").put("number", "0x" + Long.toHexString(sample.path("blockNumber").asLong()))
                            .set("hash", sample.get("blockHash"));
                }
            }
            case "eth_call" -> {
                JsonNode pin = JSON.createObjectNode().put("requireCanonical", true).set("blockHash", sample.get("blockHash"));
                if (!pin.equals(params.get(1))) return;
                String to = params.at("/0/to").asText();
                String data = params.at("/0/data").asText();
                if (!to.equalsIgnoreCase("0x8Dc178eFB8111BB0973Dd9d722ebeFF267c98F94")) return;
                if (data.equals("0xdc4c90d3")) {
                    reply.put("result", "0x0000000000000000000000008366a39cc670b4001a1121b8f6a443a643e40951");
                    return;
                }
                for (JsonNode call : sample.path("calls")) {
                    if (!to.equalsIgnoreCase(call.path("to").asText()) || !data.equals(call.path("data").asText())) continue;
                    if (call.has("result")) reply.set("result", call.get("result"));
                    else reply.set("error", JSON.readTree(call.get("error").asText()));
                    return;
                }
            }
        }
    }

    @AfterEach
    void stop() { server.stop(0); }

    private ApiFailure buyFailure() {
        return assertThrows(ApiFailure.class, () -> new V4QuoteService(quoter).quote(
                QuoteFixtures.CHAIN_ID, QuoteFixtures.V4_POOL, QuoteTerms.Direction.BUY, "100000000", 50));
    }

    @Test
    void previewsSellWithPinnedAmountsAndObservationTime() {
        Clock clock = Clock.fixed(Instant.parse("2026-12-07T00:00:00Z"), ZoneOffset.UTC);
        V4QuoteService.Quote quote = new V4QuoteService(quoter, clock).quote(
                QuoteFixtures.CHAIN_ID, QuoteFixtures.V4_POOL, QuoteTerms.Direction.SELL, "1000000000000000000", 50);

        assertEquals(QuoteFixtures.RBLX, quote.tokenIn().address());
        assertEquals(QuoteFixtures.USDG, quote.tokenOut().address());
        assertEquals("1000000000000000000", quote.amountInRaw());
        assertEquals("50041252", quote.expectedOutRaw());
        assertEquals("49791045", quote.minimumOutRaw());
        assertEquals(sample.path("blockNumber").asLong(), quote.blockNumber());
        assertEquals(sample.path("blockHash").asText(), quote.blockHash());
        assertEquals(clock.instant(), quote.observedAt());
        assertFalse(quote.executable());
    }

    @Test
    void replaysBothPinnedQuotesFromFrozenCalldata() throws IOException {
        assertEquals(new V4Quoter.Observation(sample.path("blockNumber").asLong(), sample.path("blockHash").asText(),
                BigInteger.valueOf(50_041_252)), quoter.quote(route(), false, BigInteger.TEN.pow(18)));
        assertEquals("INSUFFICIENT_LIQUIDITY", assertThrows(V4Quoter.QuoteUnavailable.class, this::buy).reason());
    }

    @Test
    void matchesSupportedKeyToPoolManagerInitializeEvent() throws IOException {
        JsonNode log = JSON.readTree(Path.of("src/test/resources/market/rblx-usdg-v4-initialize.json").toFile());
        assertEquals(UniswapProtocol.V4.poolManagerAddress(), log.path("address").asText());
        assertEquals(QuoteFixtures.V4_POOL, log.at("/topics/1").asText());
        assertEquals("0x" + "0".repeat(24) + QuoteFixtures.USDG.substring(2), log.at("/topics/2").asText());
        assertEquals("0x" + "0".repeat(24) + QuoteFixtures.RBLX.substring(2), log.at("/topics/3").asText());
        int feePips = VerifiedRoutes.REGISTRY.forPool(QuoteFixtures.CHAIN_ID, UniswapProtocol.V4, QuoteFixtures.V4_POOL).feePips();
        assertEquals("0x%064x%064x%s%s".formatted(feePips, QuoteFixtures.V4_TICK_SPACING,
                "0".repeat(24), UniswapProtocol.V4.defaultHooks().substring(2)), log.path("data").asText().substring(0, 194));
    }

    @Test
    void acceptsOnlyTheSelectedPoolInUnwrappedLiquidityErrors() {
        String direct = "0x7a5ed734" + QuoteFixtures.V4_POOL.substring(2);
        edit = (request, reply) -> {
            if (reply.get("error") instanceof ObjectNode error) error.put("data", direct);
        };
        assertEquals("INSUFFICIENT_LIQUIDITY", buyFailure().code());
        edit = (request, reply) -> {
            if (reply.get("error") instanceof ObjectNode error) error.put("data", "0x7a5ed734" + "ff".repeat(32));
        };
        assertEquals("QUOTE_SOURCE_UNAVAILABLE", buyFailure().code());
    }

    @Test
    void rejectsOtherPoolsSelectorsMalformedWrappersAndProviderErrors() {
        ApiFailure liquidity = buyFailure();
        assertEquals("INSUFFICIENT_LIQUIDITY", liquidity.code());
        assertEquals("INSUFFICIENT_LIQUIDITY", liquidity.getBody().getProperties().get("reason"));
        for (UnaryOperator<String> mutate : java.util.List.<java.util.function.UnaryOperator<String>>of(
                data -> data.replace("8e0915e4", "8e0915e5"), data -> data.replace("7a5ed734", "7a5ed735"),
                data -> data.replace("6190b2b0", "6190b2b1"), data -> data.substring(0, data.length() - 2),
                data -> data + "00", data -> data.substring(0, data.length() - 2) + "01",
                data -> "provider secret " + data)) {
            edit = (request, reply) -> {
                if (reply.get("error") instanceof ObjectNode error) error.put("data", mutate.apply(error.path("data").asText()));
            };
            MarketRpc.ExecutionReverted error = assertThrowsExactly(MarketRpc.ExecutionReverted.class, this::buy);
            assertFalse(error.toString().contains("provider secret"));
            ApiFailure unknown = buyFailure();
            assertEquals(503, unknown.getStatusCode().value());
            assertEquals("QUOTE_SOURCE_UNAVAILABLE", unknown.code());
            assertEquals("v4.quoter.execution_reverted", unknown.diagnostic());
        }
        edit = (request, reply) -> {
            if (reply.get("error") instanceof ObjectNode error) error.put("code", -32000).put("message", "block not canonical");
        };
        assertThrows(IOException.class, this::buy);
    }

    @Test
    void verifiesManagerChainAndOutputShape() {
        edit = (request, reply) -> {
            if (request.path("method").asText().equals("eth_chainId")) reply.put("result", "0x1");
        };
        assertThrows(IOException.class, this::buy);
        edit = (request, reply) -> {
            if (request.at("/params/0/data").asText().equals("0xdc4c90d3")) reply.put("result", "0x" + "0".repeat(64));
        };
        assertThrows(IOException.class, this::buy);
        for (String invalid : new String[]{"0x01", "0x" + "0".repeat(128)}) {
            edit = (request, reply) -> {
                if (request.at("/params/0/data").asText().startsWith("0xaa9d21cb")) reply.put("result", invalid);
            };
            assertThrows(IOException.class, () -> quoter.quote(route(), false, BigInteger.TEN.pow(18)));
        }
    }

    @Test
    void acceptsFullUint128AndRejectsOutOfRangeInputs() throws IOException {
        BigInteger limit = BigInteger.ONE.shiftLeft(128);
        for (BigInteger invalid : new BigInteger[]{null, BigInteger.ZERO, BigInteger.ONE.negate(), limit}) {
            assertThrows(IllegalArgumentException.class, () -> quoter.quote(route(), false, invalid));
        }
        String sell = null;
        for (JsonNode value : sample.path("calls").findValues("data")) {
            String data = value.asText();
            if (data.startsWith("0xaa9d21cb") && data.contains("0de0b6b3a7640000")) {
                sell = data;
                break;
            }
        }
        if (sell == null) throw new AssertionError("Expected a sell calldata sample");
        String maxInput = sell.replace("0".repeat(48) + "0de0b6b3a7640000", "0".repeat(32) + "f".repeat(32));
        edit = (request, reply) -> {
            if (request.at("/params/0/data").asText().equals(maxInput)) reply.put("result", "0x" + "%064x%064x".formatted(1, 1));
        };
        assertEquals(BigInteger.ONE, quoter.quote(route(), false, limit.subtract(BigInteger.ONE)).amountOut());
    }

    private VerifiedRoute route() {
        return VerifiedRoutes.REGISTRY.forPool(QuoteFixtures.CHAIN_ID, UniswapProtocol.V4, QuoteFixtures.V4_POOL);
    }

    private void buy() throws IOException { quoter.quote(route(), true, BigInteger.valueOf(100_000_000)); }
}
