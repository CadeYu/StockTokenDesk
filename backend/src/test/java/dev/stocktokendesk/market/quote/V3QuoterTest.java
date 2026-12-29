package dev.stocktokendesk.market.quote;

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

public class V3QuoterTest {
    private static final ObjectMapper JSON = new ObjectMapper();
    private HttpServer server;
    private JsonNode sample;
    private V3Quoter quoter;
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
                recordedResponse(sample, request, reply);
                edit.accept(request, reply);
                byte[] body = JSON.writeValueAsBytes(reply);
                exchange.sendResponseHeaders(200, body.length);
                exchange.getResponseBody().write(body);
            }
        });
        server.start();
        quoter = new V3Quoter(URI.create("http://127.0.0.1:" + server.getAddress().getPort()));
    }

    public static void recordedResponse(JsonNode sample, JsonNode request, ObjectNode reply) {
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
                if (to.equalsIgnoreCase("0x1f7d7550b1b028f7571e69a784071f0205fd2efa") && data.equals("0x1698ee82"
                        + "0000000000000000000000005fc5360d0400a0fd4f2af552add042d716f1d168"
                        + "000000000000000000000000f0c4bf4c582cb3836e98394b1d4e7b7281101be8" + "0".repeat(60) + "2710")) {
                    reply.put("result", "0x" + "0".repeat(24) + "2ef5945cd5664876b6481fdacfaa2942995a4da8");
                }
                for (JsonNode call : sample.path("calls")) {
                    if (to.equalsIgnoreCase(call.path("to").asText()) && data.equals(call.path("data").asText())) {
                        reply.set("result", call.get("result"));
                    }
                }
            }
        }
    }

    @AfterEach
    void stop() { server.stop(0); }

    private ApiFailure buyFailure() {
        return assertThrows(ApiFailure.class, () -> new V3QuoteService(quoter).quote(
                QuoteFixtures.CHAIN_ID, QuoteFixtures.V3_POOL, QuoteTerms.Direction.BUY, "100000000", 50));
    }

    @Test
    void previewsBuyWithPinnedAmountsAndObservationTime() {
        Clock clock = Clock.fixed(Instant.parse("2026-12-07T00:00:00Z"), ZoneOffset.UTC);
        V3QuoteService.Quote quote = new V3QuoteService(quoter, clock).quote(
                QuoteFixtures.CHAIN_ID, QuoteFixtures.V3_POOL, QuoteTerms.Direction.BUY, "100000000", 50);

        assertEquals(QuoteFixtures.USDG, quote.tokenIn().address());
        assertEquals(QuoteFixtures.RBLX, quote.tokenOut().address());
        assertEquals("100000000", quote.amountInRaw());
        assertEquals("1643513297310971270", quote.expectedOutRaw());
        assertEquals("1635295730824416413", quote.minimumOutRaw());
        assertEquals(sample.path("blockNumber").asLong(), quote.blockNumber());
        assertEquals(sample.path("blockHash").asText(), quote.blockHash());
        assertEquals(clock.instant(), quote.observedAt());
        assertFalse(quote.executable());
    }

    @Test
    void replaysBothHistoricalQuotes() throws IOException {
        for (JsonNode row : sample.path("rows")) {
            if (!row.path("protocol").asText().equals("v3")) continue;
            V3Quoter.Observation expected = new V3Quoter.Observation(sample.path("blockNumber").asLong(), sample.path("blockHash").asText(),
                    new BigInteger(row.path("amountOut").asText()));
            assertEquals(expected, quoter.quote(route(), row.path("direction").asText().equals("buy"), new BigInteger(row.path("amountIn").asText())));
        }
    }

    @Test
    void rejectsAmbiguousConsumptionInBothDirectionsAndZeroOutput() {
        for (boolean buy : new boolean[]{true, false}) {
            BigInteger limit = new BigInteger(buy ? "4295128740" : "1461446703485210103287273052203988822378723970341");
            onQuoter(reply -> {
                String tuple = reply.path("result").asText();
                reply.put("result", tuple.substring(0, 66) + "%064x".formatted(limit) + tuple.substring(130));
            });
            assertThrows(V3Quoter.QuoteUnavailable.class, () -> quoter.quote(route(), buy, buy ? BigInteger.valueOf(100000000) : BigInteger.TEN.pow(18)));
        }
        onQuoter(reply -> reply.put("result", "0x" + "0".repeat(64) + reply.path("result").asText().substring(66)));
        assertThrows(V3Quoter.QuoteUnavailable.class, this::buy);
    }

    @Test
    void distinguishesRevertFromProviderFaultAndMalformedTuple() {
        onQuoter(reply -> error(reply, 3, "execution reverted"));
        assertThrows(V3Quoter.QuoteUnavailable.class, this::buy);
        onQuoter(reply -> error(reply, -32000, "block not canonical"));
        assertThrows(IOException.class, this::buy);
        onQuoter(reply -> reply.put("result", "0x01"));
        assertThrows(IOException.class, this::buy);
    }

    @Test
    void verifiesDeploymentAndInput() {
        edit = (request, reply) -> {
            if (request.path("method").asText().equals("eth_chainId")) reply.put("result", "0x1");
        };
        assertThrows(IOException.class, this::buy);
        edit = (request, reply) -> {
            if (request.at("/params/0/data").asText().startsWith("0x1698ee82")) reply.put("result", "0x" + "0".repeat(64));
        };
        assertThrows(IOException.class, this::buy);
        assertThrows(IllegalArgumentException.class, () -> quoter.quote(route(), true, BigInteger.ZERO));
        assertThrows(IllegalArgumentException.class, () -> quoter.quote(route(), false, BigInteger.ONE.shiftLeft(255)));
    }

    @Test
    void distinguishesFactoryAndQuoterRevertsWithoutExposingProviderText() {
        edit = (request, reply) -> {
            if (request.at("/params/0/data").asText().startsWith("0x1698ee82")) error(reply, 3, "provider secret");
        };
        ApiFailure factory = buyFailure();
        assertEquals(503, factory.getStatusCode().value());
        assertEquals("QUOTE_SOURCE_UNAVAILABLE", factory.code());
        assertEquals("v3.factory.execution_reverted", factory.diagnostic());
        onQuoter(reply -> error(reply, 3, "provider secret"));
        ApiFailure quoterFailure = buyFailure();
        assertEquals(422, quoterFailure.getStatusCode().value());
        assertEquals("QUOTE_UNAVAILABLE_FOR_AMOUNT", quoterFailure.code());
        assertEquals("v3.quoter.execution_reverted", quoterFailure.diagnostic());
    }

    @Test
    void distinguishesRoundedMinimumFromUnavailableLiquidity() {
        onQuoter(reply -> reply.put("result", "0x" + "%064x".formatted(1) + reply.path("result").asText().substring(66)));
        ApiFailure rounded = buyFailure();
        assertEquals(422, rounded.getStatusCode().value());
        assertEquals("MINIMUM_OUTPUT_ROUNDS_TO_ZERO", rounded.code());
        assertEquals("v3.minimum_output.rounded_zero", rounded.diagnostic());
    }

    private VerifiedRoute route() {
        return VerifiedRoutes.REGISTRY.forPool(QuoteFixtures.CHAIN_ID, UniswapProtocol.V3, QuoteFixtures.V3_POOL);
    }

    private void buy() throws IOException { quoter.quote(route(), true, BigInteger.valueOf(100000000)); }

    private void onQuoter(java.util.function.Consumer<ObjectNode> change) {
        edit = (request, reply) -> {
            if (request.at("/params/0/to").asText().equalsIgnoreCase(UniswapProtocol.V3.quoterAddress())) change.accept(reply);
        };
    }

    private static void error(ObjectNode reply, int code, String message) {
        reply.remove("result");
        reply.putObject("error").put("code", code).put("message", message);
    }
}
