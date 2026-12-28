package dev.stocktokendesk.catalog;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import dev.stocktokendesk.http.ProviderHttp;
import java.io.IOException;
import java.net.URI;
import java.time.Duration;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;

final class SecCompanyFactsClient {
    private static final String FACTS_FIELD = "facts";
    private static final String CIK_PATH_PREFIX = "/CIK";
    private static final int NOT_FOUND_STATUS = 404;
    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(5);
    private static final Duration REQUEST_TIMEOUT = Duration.ofSeconds(15);
    private static final int MAX_RESPONSE_BYTES = 32 * 1024 * 1024;

    private final SecCompanyFactsHttpClient client;
    private final ObjectMapper objectMapper;
    private final URI baseUri;

    SecCompanyFactsClient(SecCompanyFactsHttpClient client, ObjectMapper objectMapper, URI baseUri) {
        this.client = client;
        this.objectMapper = objectMapper;
        this.baseUri = baseUri;
    }

    static SecCompanyFactsClient create(org.springframework.web.reactive.function.client.WebClient.Builder builder,
                                        ObjectMapper objectMapper, URI baseUri) {
        SecCompanyFactsHttpClient client = ProviderHttp.create(SecCompanyFactsHttpClient.class, builder,
                CONNECT_TIMEOUT, MAX_RESPONSE_BYTES);
        return new SecCompanyFactsClient(client, objectMapper, baseUri);
    }

    JsonNode fetch(String cik) throws IOException {
        URI endpoint = URI.create(baseUri.toString().replaceAll("/$", "") + CIK_PATH_PREFIX + cik + ".json");
        byte[] response;
        try {
            response = ProviderHttp.await(client.companyFacts(endpoint), REQUEST_TIMEOUT);
        } catch (ProviderHttp.Failure failure) {
            if (Integer.valueOf(NOT_FOUND_STATUS).equals(failure.statusCode())) {
                return JsonNodeFactory.instance.objectNode().set(FACTS_FIELD, JsonNodeFactory.instance.objectNode());
            }
            throw failure;
        }
        try {
            JsonNode document = objectMapper.readTree(response);
            if (document == null || !document.isObject() || !document.path(FACTS_FIELD).isObject()) {
                throw new IOException("SEC Company Facts response has an invalid shape");
            }
            return document;
        } catch (com.fasterxml.jackson.core.JsonProcessingException malformed) {
            throw new IOException("SEC Company Facts response is not valid JSON", malformed);
        }
    }
}
