package dev.stocktokendesk.market.rpc;

import dev.stocktokendesk.chain.BlockNumberFormat;
import dev.stocktokendesk.chain.EvmAddressFormat;
import dev.stocktokendesk.chain.EvmQuantityFormat;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import dev.stocktokendesk.chain.AbiHexFormat;
import dev.stocktokendesk.http.ProviderHttp;
import dev.stocktokendesk.http.HttpScheme;
import java.io.IOException;
import java.math.BigInteger;
import java.net.URI;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.concurrent.atomic.AtomicLong;
import org.springframework.web.reactive.function.client.WebClient;

public final class MarketRpc {
    private static final String JSON_RPC_VERSION = "2.0";
    private static final String CHAIN_ID_METHOD = MarketRpcMethods.ETH_CHAIN_ID;
    private static final String CALL_METHOD = MarketRpcMethods.ETH_CALL;
    private static final String EXECUTION_REVERTED_MESSAGE = "execution reverted";
    private static final Pattern RPC_QUANTITY = Pattern.compile(EvmAddressFormat.PREFIX + "(?:0|[1-9a-fA-F][0-9a-fA-F]*)");
    public static final ObjectMapper JSON = new ObjectMapper()
            .enable(DeserializationFeature.FAIL_ON_READING_DUP_TREE_KEY, DeserializationFeature.FAIL_ON_TRAILING_TOKENS);
    private final JsonRpcHttpClient client;
    private final AtomicLong ids = new AtomicLong();
    private final URI endpoint;
    private final int expectedChainId;

    private enum RpcErrorCode {
        EXECUTION_REVERTED(3),
        INTERNAL_ERROR(-32_000),
        EXECUTION_ERROR(-32_015);

        private final int value;

        RpcErrorCode(int value) {
            this.value = value;
        }

        private boolean matches(int code) {
            return value == code;
        }
    }

    private enum FailureReason {
        WRONG_CHAIN("wrong_chain"),
        INVALID_JSON("invalid_json"),
        INVALID_ENVELOPE("invalid_envelope"),
        RESPONSE_ID_MISMATCH("response_id_mismatch"),
        MALFORMED_RPC_ERROR("malformed_rpc_error"),
        RPC_ERROR("rpc_error"),
        MISSING_RESULT("missing_result"),
        INVALID_RESULT("invalid_result");

        private final String code;

        FailureReason(String code) {
            this.code = code;
        }
    }

    public MarketRpc(URI endpoint) {
        this(WebClient.builder(), endpoint, dev.stocktokendesk.RobinhoodChain.MAINNET_ID);
    }

    public MarketRpc(WebClient.Builder builder, URI endpoint, int expectedChainId) {
        this.client = ProviderHttp.create(JsonRpcHttpClient.class, builder, MarketRpcDefaults.CONNECT_TIMEOUT,
                MarketRpcDefaults.MAX_RESPONSE_BYTES);
        this.endpoint = endpoint;
        this.expectedChainId = expectedChainId;
    }

    public static URI configuredEndpoint(String value) {
        if (value == null || value.isBlank()) return null;
        try {
            URI uri = URI.create(value);
            if (uri.getHost() == null || uri.getUserInfo() != null || uri.getFragment() != null) return null;
            return HttpScheme.HTTPS.matches(uri) || HttpScheme.HTTP.matches(uri)
                    ? uri : null;
        } catch (IllegalArgumentException invalid) {
            return null;
        }
    }

    public void verifyChain() throws IOException {
        if (!quantity(expectedChainId).equalsIgnoreCase(
                call(CHAIN_ID_METHOD, JSON.createArrayNode()).textValue())) {
            throw new Failure(FailureReason.WRONG_CHAIN);
        }
    }

    public Instant latestBlockTimestamp() throws IOException {
        JsonNode block = call(MarketRpcMethods.ETH_GET_BLOCK_BY_NUMBER,
                blockByNumberParams(MarketRpcFields.LATEST_BLOCK_TAG));
        return blockTimestamp(block);
    }

    public static ArrayNode blockByNumberParams(String blockTag) {
        return JSON.createArrayNode().add(blockTag).add(MarketRpcDefaults.TRANSACTION_HASHES_ONLY);
    }

    public static String quantity(long value) {
        if (!BlockNumberFormat.isValid(value)) {
            throw new IllegalArgumentException(MarketRpcValidationMessages.RPC_QUANTITY_NEGATIVE);
        }
        return EvmQuantityFormat.encode(value);
    }

    public Map<Long, Instant> blockTimestamps(List<Long> blockNumbers) throws IOException {
        if (blockNumbers.isEmpty()) return Map.of();
        ArrayNode requests = JSON.createArrayNode();
        Map<Long, Long> requestBlocks = new HashMap<>();
        for (Long blockNumber : blockNumbers) {
            long id = ids.incrementAndGet();
            ObjectNode request = JSON.createObjectNode().put(MarketRpcFields.JSON_RPC_VERSION, JSON_RPC_VERSION)
                    .put(MarketRpcFields.JSON_RPC_ID, id).put(MarketRpcFields.JSON_RPC_METHOD,
                            MarketRpcMethods.ETH_GET_BLOCK_BY_NUMBER);
            request.set(MarketRpcFields.JSON_RPC_PARAMS, blockByNumberParams(quantity(blockNumber)));
            requests.add(request);
            requestBlocks.put(id, blockNumber);
        }
        byte[] response = ProviderHttp.await(client.exchange(endpoint, requests.toString()),
                MarketRpcDefaults.REQUEST_TIMEOUT);
        JsonNode replies;
        try {
            replies = JSON.readTree(response);
        } catch (JsonProcessingException malformed) {
            throw new Failure(FailureReason.INVALID_JSON);
        }
        requireRpc(replies != null && replies.isArray() && replies.size() == requestBlocks.size(),
                FailureReason.INVALID_ENVELOPE);
        Map<Long, Instant> result = new HashMap<>();
        for (JsonNode reply : replies) {
            requireRpc(reply.path(MarketRpcFields.JSON_RPC_VERSION).asText().equals(JSON_RPC_VERSION)
                    && reply.path(MarketRpcFields.JSON_RPC_ID).canConvertToLong(), FailureReason.INVALID_ENVELOPE);
            long id = reply.get(MarketRpcFields.JSON_RPC_ID).longValue();
            requireRpc(requestBlocks.containsKey(id), FailureReason.RESPONSE_ID_MISMATCH);
            if (reply.has(MarketRpcFields.JSON_RPC_ERROR)) {
                throw new Failure(FailureReason.RPC_ERROR);
            }
            requireRpc(reply.hasNonNull(MarketRpcFields.JSON_RPC_RESULT), FailureReason.MISSING_RESULT);
            result.put(requestBlocks.get(id), blockTimestamp(reply.get(MarketRpcFields.JSON_RPC_RESULT)));
        }
        requireRpc(result.size() == requestBlocks.size(), FailureReason.INVALID_ENVELOPE);
        return Map.copyOf(result);
    }

    public JsonNode call(String method, ArrayNode params) throws IOException {
        long id = ids.incrementAndGet();
        ObjectNode body = JSON.createObjectNode().put(MarketRpcFields.JSON_RPC_VERSION, JSON_RPC_VERSION)
                .put(MarketRpcFields.JSON_RPC_ID, id).put(MarketRpcFields.JSON_RPC_METHOD, method);
        body.set(MarketRpcFields.JSON_RPC_PARAMS, params);
        byte[] response = ProviderHttp.await(client.exchange(endpoint, body.toString()), MarketRpcDefaults.REQUEST_TIMEOUT);
        JsonNode reply;
        try {
            reply = JSON.readTree(response);
        } catch (JsonProcessingException malformed) {
            throw new Failure(FailureReason.INVALID_JSON);
        }
        requireRpc(reply != null && JSON_RPC_VERSION.equals(reply.path(MarketRpcFields.JSON_RPC_VERSION).textValue())
                && reply.path(MarketRpcFields.JSON_RPC_ID).isIntegralNumber()
                && reply.get(MarketRpcFields.JSON_RPC_ID).canConvertToLong(), FailureReason.INVALID_ENVELOPE);
        requireRpc(reply.get(MarketRpcFields.JSON_RPC_ID).longValue() == id, FailureReason.RESPONSE_ID_MISMATCH);
        if (reply.has(MarketRpcFields.JSON_RPC_ERROR)) {
            JsonNode error = reply.path(MarketRpcFields.JSON_RPC_ERROR);
            requireRpc(!reply.has(MarketRpcFields.JSON_RPC_RESULT) && error.path(MarketRpcFields.ERROR_CODE).isIntegralNumber()
                    && error.path(MarketRpcFields.ERROR_CODE).canConvertToInt() && error.path(MarketRpcFields.ERROR_MESSAGE).isTextual(),
                    FailureReason.MALFORMED_RPC_ERROR);
            int code = error.get(MarketRpcFields.ERROR_CODE).intValue();
            String message = error.get(MarketRpcFields.ERROR_MESSAGE).textValue();
            if (method.equals(CALL_METHOD) && isExecutionReverted(code, message)) {
                throw new ExecutionReverted(error.path(MarketRpcFields.DATA).textValue());
            }
            throw new Failure(FailureReason.RPC_ERROR);
        }
        requireRpc(reply.hasNonNull(MarketRpcFields.JSON_RPC_RESULT), FailureReason.MISSING_RESULT);
        return reply.get(MarketRpcFields.JSON_RPC_RESULT);
    }

    private static Instant blockTimestamp(JsonNode block) throws IOException {
        return Instant.ofEpochSecond(quantity(block, MarketRpcFields.BLOCK_TIMESTAMP,
                MarketRpcLimits.BLOCK_NUMBER_MAX_BITS));
    }

    private static boolean isExecutionReverted(int code, String message) {
        boolean knownRevertCode = RpcErrorCode.EXECUTION_REVERTED.matches(code);
        boolean providerRevertMessage = (RpcErrorCode.INTERNAL_ERROR.matches(code)
                || RpcErrorCode.EXECUTION_ERROR.matches(code))
                && (message.equals(EXECUTION_REVERTED_MESSAGE)
                || message.startsWith(EXECUTION_REVERTED_MESSAGE + ":"));
        return knownRevertCode || providerRevertMessage;
    }

    public static final class Failure extends IOException {
        private final FailureReason reason;

        private Failure(FailureReason reason) {
            this(reason, reason.code);
        }

        private Failure(FailureReason reason, String message) {
            super(message);
            this.reason = reason;
        }
    }

    public static String reason(IOException failure) {
        if (failure instanceof ProviderHttp.Failure provider) return provider.reason();
        if (failure instanceof ExecutionReverted) return MarketRpcReasons.EXECUTION_REVERTED;
        if (failure instanceof Failure rpcFailure) return rpcFailure.reason.code;
        return MarketRpcReasons.IO_FAILURE;
    }

    public static final class ExecutionReverted extends IOException {
        private final String data;

        private ExecutionReverted(String payload) {
            super(MarketRpcValidationMessages.EXECUTION_REVERTED);
            data = payload != null && payload.length() <= MarketRpcLimits.MAX_REVERT_DATA_HEX_LENGTH
                    && (payload.length() % AbiHexFormat.BYTE_HEX_LENGTH) == 0
                    && MarketRpcFormats.HEX_PAYLOAD.matcher(payload).matches() ? payload.toLowerCase(Locale.ROOT) : null;
        }

        public String data() { return data; }
    }

    public static long quantity(JsonNode value, String key, int bits) throws IOException {
        return quantity(value.path(key).asText(), key, bits);
    }

    public static long quantity(String text, int bits) throws IOException {
        return quantity(text, MarketRpcFields.VALUE, bits);
    }

    private static long quantity(String text, String key, int bits) throws IOException {
        require(text != null && text.length() <= MarketRpcLimits.QUANTITY_MAX_HEX_LENGTH
                && RPC_QUANTITY.matcher(text).matches(), MarketRpcValidationMessages.invalidQuantity(key));
        BigInteger number = new BigInteger(text.substring(AbiHexFormat.HEX_PREFIX_LENGTH), AbiHexFormat.HEX_RADIX);
        require(number.bitLength() <= bits, MarketRpcValidationMessages.quantityOverflow(key));
        return number.longValueExact();
    }

    public static String hash(JsonNode value, String key) throws IOException {
        String text = value.path(key).asText();
        require(MarketRpcFormats.HASH.matcher(text).matches(), MarketRpcValidationMessages.invalidHash(key));
        return text.toLowerCase(Locale.ROOT);
    }

    private static void requireRpc(boolean valid, FailureReason reason) throws Failure {
        if (!valid) throw new Failure(reason);
    }

    public static void require(boolean valid, String message) throws IOException {
        if (!valid) throw new Failure(FailureReason.INVALID_RESULT, message);
    }
}
