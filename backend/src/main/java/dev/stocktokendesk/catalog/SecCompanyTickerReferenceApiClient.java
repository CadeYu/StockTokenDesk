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
    private static final String CIK_FIELD = "cik_str";
    private static final String TICKER_FIELD = "ticker";
    private static final String LEGAL_NAME_FIELD = "title";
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
                builder, SecHttpDefaults.STANDARD_CONNECT_TIMEOUT, SecHttpDefaults.STANDARD_MAX_RESPONSE_BYTES);
        return new SecCompanyTickerReferenceApiClient(client, objectMapper, endpoint);
    }

    @Override
    public List<SecCompanyTickerReference> fetch() throws IOException {
        byte[] response = ProviderHttp.await(client.companyTickers(endpoint), SecHttpDefaults.STANDARD_REQUEST_TIMEOUT);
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
                String cik = SecIdentifierFormat.normalizeCik(value.path(CIK_FIELD));
                String ticker = normalizeTicker(value.path(TICKER_FIELD));
                String legalName = text(value.path(LEGAL_NAME_FIELD));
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
