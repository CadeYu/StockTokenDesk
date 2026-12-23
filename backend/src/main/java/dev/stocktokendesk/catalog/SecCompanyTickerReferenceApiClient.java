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

final class SecCompanyTickerReferenceApiClient implements SecCompanyTickerReferenceClient {
    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(5);
    private static final Duration REQUEST_TIMEOUT = Duration.ofSeconds(15);
    private static final int MAX_RESPONSE_BYTES = 16 * 1024 * 1024;
    private final SecCompanyTickerReferenceHttpClient client;
    private final ObjectMapper objectMapper;
    private final URI endpoint;

    private SecCompanyTickerReferenceApiClient(SecCompanyTickerReferenceHttpClient client,
                                               ObjectMapper objectMapper,
                                               URI endpoint) {
        this.client = client;
        this.objectMapper = objectMapper;
        this.endpoint = endpoint;
    }

    static SecCompanyTickerReferenceApiClient create(WebClient.Builder builder,
                                                     ObjectMapper objectMapper,
                                                     URI endpoint) {
        SecCompanyTickerReferenceHttpClient client = ProviderHttp.create(SecCompanyTickerReferenceHttpClient.class,
                builder, CONNECT_TIMEOUT, MAX_RESPONSE_BYTES);
        return new SecCompanyTickerReferenceApiClient(client, objectMapper, endpoint);
    }

    @Override
    public List<SecCompanyTickerReference> fetch() throws IOException {
        byte[] response = ProviderHttp.await(client.companyTickers(endpoint), REQUEST_TIMEOUT);
        try {
            JsonNode root = objectMapper.readTree(response);
            if (root == null || !root.isObject()) {
                throw new IOException("SEC company ticker reference must be a JSON object");
            }
            List<SecCompanyTickerReference> references = new ArrayList<>();
            java.util.Iterator<JsonNode> values = root.elements();
            while (values.hasNext()) {
                JsonNode value = values.next();
                if (!value.isObject()) {
                    continue;
                }
                String cik = normalizeCik(value.path("cik_str"));
                String ticker = normalizeTicker(value.path("ticker"));
                String legalName = text(value.path("title"));
                if (cik == null || ticker == null || legalName == null) {
                    continue;
                }
                references.add(new SecCompanyTickerReference(cik, ticker, legalName));
            }
            references.sort(Comparator.comparing(SecCompanyTickerReference::ticker)
                    .thenComparing(SecCompanyTickerReference::cik)
                    .thenComparing(SecCompanyTickerReference::legalName));
            return List.copyOf(references);
        } catch (com.fasterxml.jackson.core.JsonProcessingException malformed) {
            throw new IOException("SEC company ticker reference is not valid JSON", malformed);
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
        String text = text(value);
        return text == null ? null : text.toUpperCase(Locale.ROOT);
    }

    private static String text(JsonNode value) {
        if (!value.isTextual() || value.textValue().isBlank()) {
            return null;
        }
        return value.textValue().trim();
    }
}
