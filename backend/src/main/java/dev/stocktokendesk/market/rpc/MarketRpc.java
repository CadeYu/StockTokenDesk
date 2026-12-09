package dev.stocktokendesk.market.rpc;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import java.io.IOException;
import java.math.BigInteger;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Locale;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicLong;

public final class MarketRpc {
    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(4);
    private static final Duration REQUEST_TIMEOUT = Duration.ofSeconds(10);
    public static final ObjectMapper JSON = new ObjectMapper()
            .enable(DeserializationFeature.FAIL_ON_READING_DUP_TREE_KEY, DeserializationFeature.FAIL_ON_TRAILING_TOKENS);
    private final HttpClient client = HttpClient.newBuilder().connectTimeout(CONNECT_TIMEOUT).build();
    private final AtomicLong ids = new AtomicLong();
    private final URI endpoint;
    private final int expectedChainId;

    public MarketRpc(URI endpoint) {
        this(endpoint, dev.stocktokendesk.RobinhoodChain.MAINNET_ID);
    }

    public MarketRpc(URI endpoint, int expectedChainId) {
        this.endpoint = endpoint;
        this.expectedChainId = expectedChainId;
    }

    public static URI configuredEndpoint(String value) {
        if (value == null || value.isBlank()) return null;
        try {
            var uri = URI.create(value);
            if (uri.getHost() == null || uri.getUserInfo() != null || uri.getFragment() != null) return null;
            return "https".equalsIgnoreCase(uri.getScheme()) || "http".equalsIgnoreCase(uri.getScheme()) ? uri : null;
        } catch (IllegalArgumentException invalid) {
            return null;
        }
    }

    public void verifyChain() throws IOException {
        require(("0x" + Integer.toHexString(expectedChainId)).equalsIgnoreCase(call("eth_chainId", JSON.createArrayNode()).textValue()), "unexpected chain ID");
    }

    public JsonNode call(String method, ArrayNode params) throws IOException {
        long id = ids.incrementAndGet();
        var body = JSON.createObjectNode().put("jsonrpc", "2.0").put("id", id).put("method", method);
        body.set("params", params);
        var request = HttpRequest.newBuilder(endpoint).timeout(REQUEST_TIMEOUT).header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body.toString())).build();
        var pending = client.sendAsync(request, HttpResponse.BodyHandlers.ofByteArray());
        HttpResponse<byte[]> response;
        try {
            response = pending.get(REQUEST_TIMEOUT.toMillis(), TimeUnit.MILLISECONDS);
        } catch (InterruptedException e) {
            pending.cancel(true);
            Thread.currentThread().interrupt();
            throw new IOException(method + " interrupted", e);
        } catch (TimeoutException e) {
            pending.cancel(true);
            throw new IOException(method + " timed out", e);
        } catch (ExecutionException e) {
            throw new IOException(method + " transport failure", e.getCause());
        }
        require(response.statusCode() == 200, method + " HTTP status " + response.statusCode());
        var reply = JSON.readTree(response.body());
        require(reply != null && "2.0".equals(reply.path("jsonrpc").textValue())
                && reply.path("id").isIntegralNumber() && reply.get("id").canConvertToLong()
                && reply.get("id").longValue() == id, method + " invalid response envelope");
        if (reply.has("error")) {
            var error = reply.path("error");
            require(!reply.has("result") && error.path("code").isIntegralNumber()
                    && error.path("code").canConvertToInt() && error.path("message").isTextual(), method + " malformed error");
            int code = error.get("code").intValue();
            String message = error.get("message").textValue();
            if (method.equals("eth_call") && (code == 3 || (code == -32000 || code == -32015)
                    && (message.equals("execution reverted") || message.startsWith("execution reverted:")))) {
                throw new ExecutionReverted(error.path("data").textValue());
            }
            throw new IOException(method + " RPC error " + code);
        }
        require(reply.hasNonNull("result"), method + " absent result");
        return reply.get("result");
    }

    public static final class ExecutionReverted extends IOException {
        private final String data;

        private ExecutionReverted(String payload) {
            super("eth_call execution reverted");
            data = payload != null && payload.length() <= 8194 && (payload.length() & 1) == 0
                    && payload.matches("0x[0-9a-fA-F]*") ? payload.toLowerCase(Locale.ROOT) : null;
        }

        public String data() { return data; }
    }

    public static long quantity(JsonNode value, String key, int bits) throws IOException {
        String text = value.path(key).asText();
        require(text.length() <= 18 && text.matches("0x(?:0|[1-9a-fA-F][0-9a-fA-F]*)"), "invalid quantity: " + key);
        var number = new BigInteger(text.substring(2), 16);
        require(number.bitLength() <= bits, "quantity overflow: " + key);
        return number.longValueExact();
    }

    public static String hash(JsonNode value, String key) throws IOException {
        String text = value.path(key).asText();
        require(text.matches("0x[0-9a-fA-F]{64}"), "invalid hash: " + key);
        return text.toLowerCase(Locale.ROOT);
    }

    public static void require(boolean valid, String message) throws IOException {
        if (!valid) throw new IOException(message);
    }
}
