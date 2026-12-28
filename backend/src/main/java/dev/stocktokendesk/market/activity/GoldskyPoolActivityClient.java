package dev.stocktokendesk.market.activity;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import dev.stocktokendesk.http.ProviderHttp;
import java.io.IOException;
import java.net.URI;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import org.springframework.web.reactive.function.client.WebClient;

public final class GoldskyPoolActivityClient implements PoolActivityProvider {
    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(5);
    private static final Duration REQUEST_TIMEOUT = Duration.ofSeconds(15);
    private static final int MAX_RESPONSE_BYTES = 32 * 1024 * 1024;
    private static final int PAGE_SIZE = 1000;
    private static final int MAX_PAGES = 100;
    private static final Pattern RAW_AMOUNT = Pattern.compile("0|[1-9][0-9]*");
    private static final Pattern INTEGER_TEXT = Pattern.compile("[0-9]+");

    private final GoldskyPoolActivityHttpClient client;
    private final ObjectMapper objectMapper;
    private final URI endpoint;
    private final String graphQlQuery;

    public GoldskyPoolActivityClient(GoldskyPoolActivityHttpClient client, ObjectMapper objectMapper, URI endpoint,
            String graphQlQuery) {
        this.client = client;
        this.objectMapper = objectMapper;
        this.endpoint = endpoint;
        this.graphQlQuery = requireQuery(graphQlQuery);
    }

    public static GoldskyPoolActivityClient create(WebClient.Builder builder, ObjectMapper objectMapper, URI endpoint,
            String graphQlQuery) {
        GoldskyPoolActivityHttpClient client = ProviderHttp.create(GoldskyPoolActivityHttpClient.class, builder,
                CONNECT_TIMEOUT, MAX_RESPONSE_BYTES);
        return new GoldskyPoolActivityClient(client, objectMapper, endpoint, graphQlQuery);
    }

    public PoolActivityResult fetch(PoolActivityQuery query) throws IOException {
        List<PoolActivityResult.Swap> swaps = new ArrayList<>();
        long lastIndexedBlock = 0;
        Instant lastIndexedAt = Instant.EPOCH;
        PoolActivityFreshnessBasis freshnessBasis = PoolActivityFreshnessBasis.LATEST_SWAP;
        for (int page = 0; page < MAX_PAGES; page++) {
            String payload = requestPayload(query, page * PAGE_SIZE);
            byte[] response = ProviderHttp.await(client.query(endpoint, payload), REQUEST_TIMEOUT);
            PoolActivityResult result = parseResponse(response);
            if (result.lastIndexedBlock() > lastIndexedBlock) {
                lastIndexedBlock = result.lastIndexedBlock();
            }
            if (result.lastIndexedAt().isAfter(lastIndexedAt)) {
                lastIndexedAt = result.lastIndexedAt();
            }
            if (result.freshnessBasis() == PoolActivityFreshnessBasis.INDEXED_BLOCK) {
                freshnessBasis = PoolActivityFreshnessBasis.INDEXED_BLOCK;
            }
            swaps.addAll(result.swaps());
            if (result.swaps().size() < PAGE_SIZE) {
                return new PoolActivityResult("GOLDSKY", lastIndexedBlock, lastIndexedAt, swaps, freshnessBasis);
            }
        }
        throw new IOException("Goldsky GraphQL pagination limit exceeded");
    }

    public PoolActivityResult query(PoolActivityQuery query) throws IOException {
        return fetch(query);
    }

    private String requestPayload(PoolActivityQuery query, int skip) throws JsonProcessingException {
        ObjectNode variables = objectMapper.createObjectNode();
        variables.put("chainId", query.chainId());
        variables.put("tokenAddress", query.tokenAddress());
        variables.set("poolIds", objectMapper.valueToTree(query.poolIds()));
        variables.put("startTime", query.startTime().getEpochSecond());
        variables.put("endTime", query.endTime().getEpochSecond());
        variables.put("bucketSeconds", query.bucketSeconds());
        variables.put("first", PAGE_SIZE);
        variables.put("skip", skip);
        ObjectNode request = objectMapper.createObjectNode();
        request.put("query", graphQlQuery);
        request.set("variables", variables);
        return objectMapper.writeValueAsString(request);
    }

    private PoolActivityResult parseResponse(byte[] response) throws IOException {
        JsonNode document;
        try {
            document = objectMapper.readTree(response);
        } catch (JsonProcessingException malformed) {
            throw new IOException("Goldsky GraphQL response is not valid JSON", malformed);
        }
        if (document == null || !document.isObject()) {
            throw invalidShape();
        }

        JsonNode errors = document.get("errors");
        if (errors != null) {
            if (!errors.isArray()) {
                throw invalidShape();
            }
            if (!errors.isEmpty()) {
                throw new IOException("Goldsky GraphQL response contains errors");
            }
        }

        JsonNode data = document.get("data");
        if (data == null || !data.isObject()) {
            throw invalidShape();
        }
        JsonNode swaps = requiredField(data, "swaps");
        JsonNode meta = requiredField(data, "_meta");
        if (!swaps.isArray() || !meta.isObject()) {
            throw invalidShape();
        }
        JsonNode block = requiredField(meta, "block");
        if (!block.isObject()) {
            throw invalidShape();
        }
        long lastIndexedBlock = requiredLong(block, "number");
        List<PoolActivityResult.Swap> parsedSwaps = requiredSwaps(swaps);
        Freshness freshness = freshness(block, parsedSwaps);
        return new PoolActivityResult("GOLDSKY", lastIndexedBlock, freshness.at(), parsedSwaps, freshness.basis());
    }

    private static Freshness freshness(JsonNode block, List<PoolActivityResult.Swap> swaps) throws IOException {
        JsonNode timestamp = block.get("timestamp");
        if (timestamp != null && !timestamp.isNull()) {
            return new Freshness(Instant.ofEpochSecond(requiredLong(block, "timestamp")),
                    PoolActivityFreshnessBasis.INDEXED_BLOCK);
        }
        Instant latestSwap = swaps.stream()
                .map(PoolActivityResult.Swap::observedAt)
                .max(Instant::compareTo)
                .orElseThrow(GoldskyPoolActivityClient::invalidShape);
        return new Freshness(latestSwap, PoolActivityFreshnessBasis.LATEST_SWAP);
    }

    private record Freshness(Instant at, PoolActivityFreshnessBasis basis) {}

    private static List<PoolActivityResult.Swap> requiredSwaps(JsonNode values) throws IOException {
        List<PoolActivityResult.Swap> result = new ArrayList<>();
        for (JsonNode value : values) {
            if (!value.isObject()) {
                throw invalidShape();
            }
            String id = requiredText(value, "id");
            String poolId = requiredText(value, "poolId");
            String protocol = requiredText(value, "protocol");
            Instant observedAt = Instant.ofEpochSecond(requiredLong(value, "timestamp"));
            long blockNumber = requiredLong(value, "blockNumber");
            String settlementAmountRaw = requiredText(value, "settlementAmountRaw");
            if (!RAW_AMOUNT.matcher(settlementAmountRaw).matches()) {
                throw invalidShape();
            }
            result.add(new PoolActivityResult.Swap(id, poolId, protocol, observedAt, blockNumber,
                    settlementAmountRaw));
        }
        return List.copyOf(result);
    }

    private static JsonNode requiredField(JsonNode object, String name) throws IOException {
        JsonNode value = object.get(name);
        if (value == null || value.isNull()) {
            throw invalidShape();
        }
        return value;
    }

    private static String requiredText(JsonNode object, String name) throws IOException {
        JsonNode value = requiredField(object, name);
        if (!value.isTextual() || value.textValue().isBlank()) {
            throw invalidShape();
        }
        return value.textValue();
    }

    private static long requiredLong(JsonNode object, String name) throws IOException {
        JsonNode value = requiredField(object, name);
        if (value.isIntegralNumber() && value.canConvertToLong() && value.longValue() >= 0) {
            return value.longValue();
        }
        if (value.isTextual() && INTEGER_TEXT.matcher(value.textValue()).matches()) {
            try {
                return Long.parseLong(value.textValue());
            } catch (NumberFormatException ignored) {
                // Fall through to the common invalid-shape error.
            }
        }
        throw invalidShape();
    }

    private static String requireQuery(String graphQlQuery) {
        if (graphQlQuery == null || graphQlQuery.isBlank()) {
            throw new IllegalArgumentException("graphQlQuery must not be blank");
        }
        if (!graphQlQuery.contains("$first") || !graphQlQuery.contains("$skip")) {
            throw new IllegalArgumentException("graphQlQuery must declare $first and $skip pagination variables");
        }
        return graphQlQuery;
    }

    private static IOException invalidShape() {
        return new IOException("Goldsky GraphQL response has an invalid shape");
    }
}
