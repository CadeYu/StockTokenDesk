package dev.stocktokendesk.catalog;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import dev.stocktokendesk.http.ProviderHttp;
import java.io.IOException;
import java.net.URI;
import java.time.Duration;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.service.annotation.GetExchange;
import reactor.core.publisher.Mono;

final class SecSubmissionClient {
    interface Http {
        @GetExchange(accept = "application/json")
        Mono<byte[]> get(URI endpoint);
    }

    private final ObjectMapper json = new ObjectMapper();
    private final Http http;

    SecSubmissionClient(String agent) {
        http = ProviderHttp.create(Http.class, WebClient.builder().defaultHeader("User-Agent", agent),
                Duration.ofSeconds(5), 16 * 1024 * 1024);
    }

    private JsonNode get(String url) throws IOException {
        return json.readTree(ProviderHttp.await(http.get(URI.create(url)), Duration.ofSeconds(15)));
    }

    Map<SecCompanyMapper.Target, String> exchanges() throws IOException {
        String file = System.getenv(CatalogPropertyKeys.SEC_EXCHANGE_FILE);
        JsonNode root = file == null ? get(SecHttpDefaults.EXCHANGE_DIRECTORY_URL)
                : json.readTree(java.nio.file.Path.of(file).toFile());
        if (!root.path("fields").equals(json.valueToTree(java.util.List.of("cik", "name", "ticker", "exchange")))
                || !root.path("data").isArray()) throw new IOException("Invalid SEC exchange directory");
        Map<SecCompanyMapper.Target, String> result = new HashMap<>();
        for (JsonNode row : root.path("data")) {
            if (!row.path(0).isIntegralNumber() || !row.path(2).isTextual() || !row.path(3).isTextual()) continue;
            String cik = String.format(Locale.ROOT, "%010d", row.get(0).longValue());
            result.merge(new SecCompanyMapper.Target(cik, row.get(2).textValue()), row.get(3).textValue(),
                    (first, next) -> first.equals(next) ? first : "");
        }
        return result;
    }

    JsonNode submissions(String cik) throws IOException {
        return get(SecHttpDefaults.SUBMISSIONS_BASE_URL + "/CIK" + cik + ".json");
    }
}
