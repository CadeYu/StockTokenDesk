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
import java.util.Comparator;
import java.util.List;
import org.springframework.web.reactive.function.client.WebClient;

public final class GoldskySchemaProbe {
    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(5);
    private static final Duration REQUEST_TIMEOUT = Duration.ofSeconds(15);
    private static final int MAX_RESPONSE_BYTES = 32 * 1024 * 1024;
    private static final String SCHEMA_QUERY = "query Schema { __schema { queryType { fields { name } } types { name kind fields { name } } } }";
    private static final String META_QUERY = "query Meta { _meta { block { number timestamp hash } deployment } }";

    private final GoldskySchemaProbeHttpClient client;
    private final ObjectMapper objectMapper;
    private final URI endpoint;

    private GoldskySchemaProbe(GoldskySchemaProbeHttpClient client, ObjectMapper objectMapper, URI endpoint) {
        this.client = client;
        this.objectMapper = objectMapper;
        this.endpoint = endpoint;
    }

    public static GoldskySchemaProbe create(WebClient.Builder builder, ObjectMapper objectMapper, URI endpoint) {
        requireEndpoint(endpoint);
        GoldskySchemaProbeHttpClient client = ProviderHttp.create(GoldskySchemaProbeHttpClient.class, builder,
                CONNECT_TIMEOUT, MAX_RESPONSE_BYTES);
        return new GoldskySchemaProbe(client, objectMapper, endpoint);
    }

    private static void requireEndpoint(URI endpoint) {
        if (endpoint == null || endpoint.getHost() == null
                || !("http".equalsIgnoreCase(endpoint.getScheme()) || "https".equalsIgnoreCase(endpoint.getScheme()))) {
            throw new IllegalArgumentException("Goldsky endpoint must use an HTTP or HTTPS host");
        }
    }

    public GoldskySchemaProbeResult probe() throws IOException {
        JsonNode schema = parseResponse(request(SCHEMA_QUERY));
        JsonNode schemaData = requiredObject(schema, "data");
        JsonNode introspection = requiredObject(schemaData, "__schema");
        List<String> queryRootFields = fieldNames(requiredArray(requiredObject(introspection, "queryType"), "fields"));
        List<GoldskySchemaProbeResult.Type> types = types(introspection.path("types"));
        if (!queryRootFields.contains("_meta")) {
            return new GoldskySchemaProbeResult(endpoint.toString(), queryRootFields, types, null,
                    "The schema does not expose the standard _meta field");
        }
        try {
            JsonNode meta = requiredObject(requiredObject(parseResponse(request(META_QUERY)), "data"), "_meta");
            return new GoldskySchemaProbeResult(endpoint.toString(), queryRootFields, types, parseMeta(meta), null);
        } catch (IOException failure) {
            return new GoldskySchemaProbeResult(endpoint.toString(), queryRootFields, types, null, failure.getMessage());
        }
    }

    private byte[] request(String query) throws IOException {
        return ProviderHttp.await(client.query(endpoint, payload(query)), REQUEST_TIMEOUT);
    }

    private String payload(String query) throws JsonProcessingException {
        ObjectNode request = objectMapper.createObjectNode();
        request.put("query", query);
        return objectMapper.writeValueAsString(request);
    }

    private JsonNode parseResponse(byte[] response) throws IOException {
        JsonNode document;
        try {
            document = objectMapper.readTree(response);
        } catch (JsonProcessingException malformed) {
            throw new IOException("Goldsky schema response is not valid JSON", malformed);
        }
        if (document == null || !document.isObject()) {
            throw new IOException("Goldsky schema response must be a JSON object");
        }
        JsonNode errors = document.get("errors");
        if (errors != null && errors.isArray() && !errors.isEmpty()) {
            throw new IOException("Goldsky GraphQL schema query contains errors");
        }
        return document;
    }

    private static JsonNode requiredObject(JsonNode parent, String field) throws IOException {
        JsonNode value = parent.get(field);
        if (value == null || !value.isObject()) {
            throw new IOException("Goldsky schema response is missing object field " + field);
        }
        return value;
    }

    private static JsonNode requiredArray(JsonNode parent, String field) throws IOException {
        JsonNode value = parent.get(field);
        if (value == null || !value.isArray()) {
            throw new IOException("Goldsky schema response is missing array field " + field);
        }
        return value;
    }

    private static List<String> fieldNames(JsonNode fields) throws IOException {
        if (!fields.isArray()) {
            throw new IOException("Goldsky schema fields must be an array");
        }
        List<String> names = new ArrayList<>();
        for (JsonNode field : fields) {
            JsonNode name = field.get("name");
            if (name == null || !name.isTextual() || name.textValue().isBlank()) {
                throw new IOException("Goldsky schema field is missing a name");
            }
            names.add(name.textValue());
        }
        names.sort(Comparator.naturalOrder());
        return List.copyOf(names);
    }

    private static List<GoldskySchemaProbeResult.Type> types(JsonNode values) throws IOException {
        if (!values.isArray()) {
            throw new IOException("Goldsky schema types must be an array");
        }
        List<GoldskySchemaProbeResult.Type> result = new ArrayList<>();
        for (JsonNode value : values) {
            JsonNode name = value.get("name");
            JsonNode kind = value.get("kind");
            if (name == null || !name.isTextual() || name.textValue().isBlank()
                    || kind == null || !kind.isTextual() || kind.textValue().isBlank()) {
                continue;
            }
            JsonNode fields = value.get("fields");
            result.add(new GoldskySchemaProbeResult.Type(name.textValue(), kind.textValue(),
                    fields == null || fields.isNull() ? List.of() : fieldNames(fields)));
        }
        result.sort(Comparator.comparing(GoldskySchemaProbeResult.Type::name));
        return List.copyOf(result);
    }

    private static GoldskySchemaProbeResult.Meta parseMeta(JsonNode meta) throws IOException {
        JsonNode block = requiredObject(meta, "block");
        long number = requiredLong(block, "number");
        long timestamp = requiredLong(block, "timestamp");
        String hash = requiredText(block, "hash");
        String deployment = requiredText(meta, "deployment");
        return new GoldskySchemaProbeResult.Meta(number, Instant.ofEpochSecond(timestamp), hash, deployment);
    }

    private static long requiredLong(JsonNode parent, String field) throws IOException {
        JsonNode value = parent.get(field);
        if (value == null || !value.isIntegralNumber() || !value.canConvertToLong()) {
            throw new IOException("Goldsky schema response is missing integer field " + field);
        }
        return value.longValue();
    }

    private static String requiredText(JsonNode parent, String field) throws IOException {
        JsonNode value = parent.get(field);
        if (value == null || !value.isTextual() || value.textValue().isBlank()) {
            throw new IOException("Goldsky schema response is missing text field " + field);
        }
        return value.textValue();
    }
}
