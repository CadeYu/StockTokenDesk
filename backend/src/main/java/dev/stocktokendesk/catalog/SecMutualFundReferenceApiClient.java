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
    private static final int MIN_REFERENCE_COLUMNS = 4;
    private static final int REGISTRANT_CIK_COLUMN = 0;
    private static final int SERIES_ID_COLUMN = 1;
    private static final int CLASS_ID_COLUMN = 2;
    private static final int TICKER_COLUMN = 3;
    private static final String DATA_FIELD = "data";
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
                SecHttpDefaults.LARGE_RESPONSE_BYTES);
        return new SecMutualFundReferenceApiClient(client, objectMapper, endpoint);
    }

    @Override
    public List<SecMutualFundReference> fetch() throws IOException {
        byte[] response = ProviderHttp.await(client.mutualFunds(endpoint), SecHttpDefaults.REFERENCE_DIRECTORY_REQUEST_TIMEOUT);
        try {
            JsonNode root = objectMapper.readTree(response);
            JsonNode data = root == null ? null : root.path(DATA_FIELD);
            if (!data.isArray()) {
                throw new IOException("SEC mutual fund reference must contain a " + DATA_FIELD + " array");
            }
            List<SecMutualFundReference> references = new ArrayList<>();
            for (JsonNode row : data) {
                if (!row.isArray() || row.size() < MIN_REFERENCE_COLUMNS) {
                    continue;
                }
                String registrantCik = SecIdentifierFormat.normalizeCik(row.get(REGISTRANT_CIK_COLUMN));
                String seriesId = text(row.get(SERIES_ID_COLUMN));
                String classId = text(row.get(CLASS_ID_COLUMN));
                String ticker = normalizeTicker(row.get(TICKER_COLUMN));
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
