package dev.stocktokendesk.catalog;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import dev.stocktokendesk.http.ProviderHttp;
import java.io.IOException;
import java.net.URI;
import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import org.springframework.http.HttpHeaders;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.http.MediaType;
import org.springframework.web.service.annotation.GetExchange;
import reactor.core.publisher.Mono;

final class SecSubmissionClient {
    private static final int CIK_COLUMN = 0;
    private static final int TICKER_COLUMN = 2;
    private static final int EXCHANGE_COLUMN = 3;
    private static final java.util.List<String> EXCHANGE_FIELDS = java.util.List.of("cik", "name", "ticker", "exchange");

    interface Http {
        @GetExchange(accept = MediaType.APPLICATION_JSON_VALUE)
        Mono<byte[]> get(URI endpoint);
    }

    private final ObjectMapper json = new ObjectMapper();
    private final Http http;

    SecSubmissionClient(String agent) {
        http = ProviderHttp.create(Http.class, WebClient.builder().defaultHeader(HttpHeaders.USER_AGENT, agent),
                SecHttpDefaults.STANDARD_CONNECT_TIMEOUT, SecHttpDefaults.STANDARD_MAX_RESPONSE_BYTES);
    }

    private JsonNode get(String url) throws IOException {
        return json.readTree(ProviderHttp.await(http.get(URI.create(url)), SecHttpDefaults.STANDARD_REQUEST_TIMEOUT));
    }

    Map<SecCompanyMapper.Target, String> exchanges() throws IOException {
        String file = System.getenv(CatalogPropertyKeys.SEC_EXCHANGE_FILE);
        JsonNode root = file == null ? get(SecHttpDefaults.EXCHANGE_DIRECTORY_URL)
                : json.readTree(java.nio.file.Path.of(file).toFile());
        if (!root.path("fields").equals(json.valueToTree(EXCHANGE_FIELDS))
                || !root.path("data").isArray()) throw new IOException("Invalid SEC exchange directory");
        Map<SecCompanyMapper.Target, String> result = new HashMap<>();
        for (JsonNode row : root.path("data")) {
            if (!row.path(TICKER_COLUMN).isTextual() || !row.path(EXCHANGE_COLUMN).isTextual()) continue;
            String cik = SecIdentifierFormat.normalizeCik(row.path(CIK_COLUMN));
            if (cik == null) continue;
            result.merge(new SecCompanyMapper.Target(cik, row.get(TICKER_COLUMN).textValue()),
                    row.get(EXCHANGE_COLUMN).textValue(),
                    (first, next) -> first.equals(next) ? first : "");
        }
        return result;
    }

    JsonNode submissions(String cik) throws IOException {
        return get(SecHttpDefaults.SUBMISSIONS_BASE_URL + SecHttpDefaults.CIK_PATH_PREFIX + cik
                + SecHttpDefaults.JSON_PATH_SUFFIX);
    }
}
