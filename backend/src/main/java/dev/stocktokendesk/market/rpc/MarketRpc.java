package dev.stocktokendesk.market.rpc;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import dev.stocktokendesk.http.ProviderHttp;
import java.io.IOException;
import java.math.BigInteger;
import java.net.URI;
import java.time.Duration;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicLong;
import org.springframework.web.reactive.function.client.WebClient;

public final class MarketRpc {
    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(4);
    private static final Duration REQUEST_TIMEOUT = Duration.ofSeconds(10);
    public static final ObjectMapper JSON = new ObjectMapper()
            .enable(DeserializationFeature.FAIL_ON_READING_DUP_TREE_KEY, DeserializationFeature.FAIL_ON_TRAILING_TOKENS);
    private static final int MAX_RESPONSE_BYTES = 16 * 1024 * 1024;
    private final JsonRpcHttpClient client;
    private final AtomicLong ids = new AtomicLong();
    private final URI endpoint;
    private final int expectedChainId;

    public MarketRpc(URI endpoint) {
        this(WebClient.builder(), endpoint, dev.stocktokendesk.RobinhoodChain.MAINNET_ID);
    }

    public MarketRpc(WebClient.Builder builder, URI endpoint, int expectedChainId) {
        this.client = ProviderHttp.create(JsonRpcHttpClient.class, builder, CONNECT_TIMEOUT, MAX_RESPONSE_BYTES);
        this.endpoint = endpoint;
        this.expectedChainId = expectedChainId;
    }

    public static URI configuredEndpoint(String value) {
        if (value == null || value.isBlank()) return null;
        try {
            URI uri = URI.create(value);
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
        ObjectNode body = JSON.createObjectNode().put("jsonrpc", "2.0").put("id", id).put("method", method);
        body.set("params", params);
        byte[] response = ProviderHttp.await(client.exchange(endpoint, body.toString()), REQUEST_TIMEOUT);
        JsonNode reply;
        try {
            reply = JSON.readTree(response);
        } catch (JsonProcessingException malformed) {
            throw new IOException(method + " invalid JSON response");
        }
        require(reply != null && "2.0".equals(reply.path("jsonrpc").textValue())
                && reply.path("id").isIntegralNumber() && reply.get("id").canConvertToLong()
                && reply.get("id").longValue() == id, method + " invalid response envelope");
        if (reply.has("error")) {
            JsonNode error = reply.path("error");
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
        BigInteger number = new BigInteger(text.substring(2), 16);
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
