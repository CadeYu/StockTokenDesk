package dev.stocktokendesk.catalog;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.URI;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.web.reactive.function.client.ClientResponse;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

class SecCompanyFactsClientTest {
    @Test
    void requestsTheConfiguredCikEndpoint() throws Exception {
        WebClient.Builder builder = WebClient.builder().exchangeFunction(request -> {
            assertEquals("https://sec.test/api/xbrl/companyfacts/CIK0001315098.json", request.url().toString());
            assertEquals("StockTokenDesk/test", request.headers().getFirst(HttpHeaders.USER_AGENT));
            return Mono.just(ClientResponse.create(HttpStatus.OK)
                    .header(HttpHeaders.CONTENT_TYPE, "application/json")
                    .body("{\"facts\":{}}")
                    .build());
        });
        SecCompanyFactsClient client = SecCompanyFactsClient.create(builder.defaultHeader(HttpHeaders.USER_AGENT,
                "StockTokenDesk/test"), new ObjectMapper(), URI.create("https://sec.test/api/xbrl/companyfacts"));

        assertEquals(true, client.fetch("0001315098").path("facts").isObject());
    }
    @Test
    void treatsMissingCompanyFactsAsAnEmptyFactsDocument() throws Exception {
        WebClient.Builder builder = WebClient.builder().exchangeFunction(request ->
                Mono.just(ClientResponse.create(HttpStatus.NOT_FOUND).build()));
        SecCompanyFactsClient client = SecCompanyFactsClient.create(builder.defaultHeader(HttpHeaders.USER_AGENT,
                "StockTokenDesk/test"), new ObjectMapper(), URI.create("https://sec.test/api/xbrl/companyfacts"));

        assertTrue(client.fetch("0000000000").path("facts").isObject());
        assertEquals(0, client.fetch("0000000000").path("facts").size());
    }

}
