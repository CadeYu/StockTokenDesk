package dev.stocktokendesk.catalog;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import dev.stocktokendesk.http.ProviderHttp;
import java.io.IOException;
import java.net.URI;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import org.springframework.web.reactive.function.client.WebClient;

final class SecMutualFundReferenceApiClient implements SecMutualFundReferenceClient {
    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(5);
    private static final Duration REQUEST_TIMEOUT = Duration.ofSeconds(30);
    private static final int MAX_RESPONSE_BYTES = 32 * 1024 * 1024;
    private final SecMutualFundReferenceHttpClient client;
    private final ObjectMapper objectMapper;
    private final URI endpoint;

    private SecMutualFundReferenceApiClient(SecMutualFundReferenceHttpClient client,
                                            ObjectMapper objectMapper,
                                            URI endpoint) {
        this.client = client;
        this.objectMapper = objectMapper;
        this.endpoint = endpoint;
    }

    static SecMutualFundReferenceApiClient create(WebClient.Builder builder,
                                                  ObjectMapper objectMapper,
                                                  URI endpoint) {
        SecMutualFundReferenceHttpClient client = ProviderHttp.create(
                SecMutualFundReferenceHttpClient.class, builder, CONNECT_TIMEOUT, MAX_RESPONSE_BYTES);
        return new SecMutualFundReferenceApiClient(client, objectMapper, endpoint);
    }

    @Override
    public List<SecMutualFundReference> fetch() throws IOException {
        byte[] response = ProviderHttp.await(client.mutualFunds(endpoint), REQUEST_TIMEOUT);
        try {
            JsonNode root = objectMapper.readTree(response);
            JsonNode data = root == null ? null : root.path("data");
            if (!data.isArray()) {
                throw new IOException("SEC mutual fund reference must contain a data array");
            }
            List<SecMutualFundReference> references = new ArrayList<>();
            for (JsonNode row : data) {
                if (!row.isArray() || row.size() < 4) {
                    continue;
                }
                String registrantCik = normalizeCik(row.get(0));
                String seriesId = text(row.get(1));
                String classId = text(row.get(2));
                String ticker = normalizeTicker(row.get(3));
                if (registrantCik == null || seriesId == null || classId == null || ticker == null) {
                    continue;
                }
                references.add(new SecMutualFundReference(registrantCik, seriesId, classId, ticker));
            }
            references.sort(Comparator.comparing(SecMutualFundReference::ticker)
                    .thenComparing(SecMutualFundReference::registrantCik)
                    .thenComparing(SecMutualFundReference::seriesId)
                    .thenComparing(SecMutualFundReference::classId));
            return List.copyOf(references);
        } catch (com.fasterxml.jackson.core.JsonProcessingException malformed) {
            throw new IOException("SEC mutual fund reference is not valid JSON", malformed);
        }
    }

    private static String normalizeCik(JsonNode value) {
        if (!value.isIntegralNumber() || !value.canConvertToLong()) {
            return null;
        }
        long number = value.longValue();
        if (number < 0 || number > 9_999_999_999L) {
            return null;
        }
        return String.format(Locale.ROOT, "%010d", number);
    }

    private static String normalizeTicker(JsonNode value) {
        String valueText = text(value);
        return valueText == null ? null : valueText.toUpperCase(Locale.ROOT);
    }

    private static String text(JsonNode value) {
        if (value == null || !value.isTextual() || value.textValue().isBlank()) {
            return null;
        }
        return value.textValue().trim();
    }
}
