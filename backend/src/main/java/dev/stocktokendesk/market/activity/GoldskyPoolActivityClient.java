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

public final class GoldskyPoolActivityClient {
    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(5);
    private static final Duration REQUEST_TIMEOUT = Duration.ofSeconds(15);
    private static final int MAX_RESPONSE_BYTES = 32 * 1024 * 1024;
    private static final Pattern RAW_AMOUNT = Pattern.compile("0|[1-9][0-9]*");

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

    public GoldskyPoolActivityResult fetch(PoolActivityQuery query) throws IOException {
        String payload = requestPayload(query);
        byte[] response = ProviderHttp.await(client.query(endpoint, payload), REQUEST_TIMEOUT);
        return parseResponse(response);
    }

    public GoldskyPoolActivityResult query(PoolActivityQuery query) throws IOException {
        return fetch(query);
    }

    private String requestPayload(PoolActivityQuery query) throws JsonProcessingException {
        ObjectNode variables = objectMapper.createObjectNode();
        variables.put("chainId", query.chainId());
        variables.put("tokenAddress", query.tokenAddress());
        variables.set("poolIds", objectMapper.valueToTree(query.poolIds()));
        variables.put("startTime", query.startTime().toString());
        variables.put("endTime", query.endTime().toString());
        variables.put("bucketSeconds", query.bucketSeconds());
        ObjectNode request = objectMapper.createObjectNode();
        request.put("query", graphQlQuery);
        request.set("variables", variables);
        return objectMapper.writeValueAsString(request);
    }

    private GoldskyPoolActivityResult parseResponse(byte[] response) throws IOException {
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
        JsonNode activity = data.get("poolActivity");
        if (activity == null || !activity.isObject()) {
            throw invalidShape();
        }

        String source = requiredText(activity, "source");
        long lastIndexedBlock = requiredLong(activity, "lastIndexedBlock");
        Instant lastIndexedAt = requiredInstant(activity, "lastIndexedAt");
        List<Boolean> coverage = requiredCoverage(activity);
        List<GoldskyPoolActivityResult.Pool> pools = requiredPools(activity, coverage.size());
        return new GoldskyPoolActivityResult(source, lastIndexedBlock, lastIndexedAt, pools, coverage);
    }

    private static List<Boolean> requiredCoverage(JsonNode activity) throws IOException {
        JsonNode value = requiredField(activity, "coverage");
        if (!value.isArray()) {
            throw invalidShape();
        }
        List<Boolean> coverage = new ArrayList<>();
        for (JsonNode item : value) {
            if (!item.isBoolean()) {
                throw invalidShape();
            }
            coverage.add(item.booleanValue());
        }
        return List.copyOf(coverage);
    }

    private static List<GoldskyPoolActivityResult.Pool> requiredPools(JsonNode activity, int coverageSize)
            throws IOException {
        JsonNode value = requiredField(activity, "pools");
        if (!value.isArray()) {
            throw invalidShape();
        }
        List<GoldskyPoolActivityResult.Pool> pools = new ArrayList<>();
        for (JsonNode item : value) {
            if (!item.isObject()) {
                throw invalidShape();
            }
            String poolId = requiredText(item, "poolId");
            List<String> volumeRaw = requiredRawAmounts(item);
            List<Integer> swapCount = requiredSwapCounts(item);
            if (volumeRaw.size() != coverageSize || swapCount.size() != coverageSize
                    || volumeRaw.size() != swapCount.size()) {
                throw invalidShape();
            }
            pools.add(new GoldskyPoolActivityResult.Pool(poolId, volumeRaw, swapCount));
        }
        return List.copyOf(pools);
    }

    private static List<String> requiredRawAmounts(JsonNode pool) throws IOException {
        JsonNode value = requiredField(pool, "volumeRaw");
        if (!value.isArray()) {
            throw invalidShape();
        }
        List<String> amounts = new ArrayList<>();
        for (JsonNode item : value) {
            if (!item.isTextual() || !RAW_AMOUNT.matcher(item.textValue()).matches()) {
                throw invalidShape();
            }
            amounts.add(item.textValue());
        }
        return List.copyOf(amounts);
    }

    private static List<Integer> requiredSwapCounts(JsonNode pool) throws IOException {
        JsonNode value = requiredField(pool, "swapCount");
        if (!value.isArray()) {
            throw invalidShape();
        }
        List<Integer> counts = new ArrayList<>();
        for (JsonNode item : value) {
            if (!item.isIntegralNumber() || !item.canConvertToInt() || item.intValue() < 0) {
                throw invalidShape();
            }
            counts.add(item.intValue());
        }
        return List.copyOf(counts);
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
        if (!value.isIntegralNumber() || !value.canConvertToLong() || value.longValue() < 0) {
            throw invalidShape();
        }
        return value.longValue();
    }

    private static Instant requiredInstant(JsonNode object, String name) throws IOException {
        String value = requiredText(object, name);
        try {
            return Instant.parse(value);
        } catch (RuntimeException malformed) {
            throw invalidShape();
        }
    }

    private static String requireQuery(String graphQlQuery) {
        if (graphQlQuery == null || graphQlQuery.isBlank()) {
            throw new IllegalArgumentException("graphQlQuery must not be blank");
        }
        return graphQlQuery;
    }

    private static IOException invalidShape() {
        return new IOException("Goldsky GraphQL response has an invalid shape");
    }
}
