package dev.stocktokendesk.catalog;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import dev.stocktokendesk.http.ProviderHttp;
import java.io.IOException;
import java.net.URI;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.service.annotation.GetExchange;
import reactor.core.publisher.Mono;

final class SecSubmissionClient {
    private static final String FIELDS = "fields";
    private static final String DATA = "data";

    private enum Column {
        CIK("cik"), NAME("name"), TICKER("ticker"), EXCHANGE("exchange");

        private final String field;

        Column(String field) {
            this.field = field;
        }

        JsonNode read(JsonNode row) {
            return row.path(ordinal());
        }

        static boolean matches(JsonNode fields) {
            Column[] columns = values();
            if (!fields.isArray() || fields.size() != columns.length) return false;
            for (Column column : columns) {
                if (!column.field.equals(column.read(fields).textValue())) return false;
            }
            return true;
        }
    }

    record Listing(String cik, String ticker) {}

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

    Map<Listing, String> exchanges() throws IOException {
        String file = System.getenv(CatalogPropertyKeys.SEC_EXCHANGE_FILE);
        JsonNode root = file == null ? get(SecHttpDefaults.EXCHANGE_DIRECTORY_URL)
                : json.readTree(Path.of(file).toFile());
        return parseExchanges(root);
    }

    static Map<Listing, String> parseExchanges(JsonNode root) throws IOException {
        JsonNode rows = root.path(DATA);
        if (!Column.matches(root.path(FIELDS)) || !rows.isArray()) {
            throw new IOException("Invalid SEC exchange directory");
        }
        Map<Listing, String> result = new HashMap<>();
        for (JsonNode row : rows) {
            String ticker = Column.TICKER.read(row).textValue();
            String exchange = Column.EXCHANGE.read(row).textValue();
            String cik = SecIdentifierFormat.normalizeCik(Column.CIK.read(row));
            if (ticker == null || exchange == null || cik == null) continue;
            result.merge(new Listing(cik, ticker), exchange,
                    (first, next) -> first.equals(next) ? first : "");
        }
        return result;
    }

    JsonNode submissions(String cik) throws IOException {
        return get(SecHttpDefaults.SUBMISSIONS_BASE_URL + SecHttpDefaults.CIK_PATH_PREFIX + cik
                + SecHttpDefaults.JSON_PATH_SUFFIX);
    }
}
