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
    private static final Duration MUTUAL_FUND_REQUEST_TIMEOUT = Duration.ofSeconds(30);
    private static final int MUTUAL_FUND_MAX_RESPONSE_BYTES = 32 * 1024 * 1024;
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
                SecMutualFundReferenceHttpClient.class, builder, SecHttpDefaults.STANDARD_CONNECT_TIMEOUT,
                MUTUAL_FUND_MAX_RESPONSE_BYTES);
        return new SecMutualFundReferenceApiClient(client, objectMapper, endpoint);
    }

    @Override
    public List<SecMutualFundReference> fetch() throws IOException {
        byte[] response = ProviderHttp.await(client.mutualFunds(endpoint), MUTUAL_FUND_REQUEST_TIMEOUT);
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
                String registrantCik = SecIdentifierFormat.normalizeCik(row.get(0));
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
