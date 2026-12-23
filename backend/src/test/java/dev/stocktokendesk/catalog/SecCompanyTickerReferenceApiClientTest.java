package dev.stocktokendesk.catalog;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.URI;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.web.reactive.function.client.ClientResponse;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

class SecCompanyTickerReferenceApiClientTest {
    @Test
    void parsesNumericKeyObjectAndPadsCik() throws Exception {
        WebClient.Builder builder = WebClient.builder().exchangeFunction(request -> {
            assertEquals("https://sec.test/files/company_tickers.json", request.url().toString());
            assertEquals("StockTokenDesk/test", request.headers().getFirst(HttpHeaders.USER_AGENT));
            return Mono.just(ClientResponse.create(HttpStatus.OK)
                    .header(HttpHeaders.CONTENT_TYPE, "application/json")
                    .body("""
                            {
                              "0": {"cik_str": 320193, "ticker": "AAPL", "title": "Apple Inc."},
                              "1": {"cik_str": 1315098, "ticker": "rblx", "title": "Roblox Corporation"},
                              "ignored": {"cik_str": "bad", "ticker": "BAD"}
                            }
                            """)
                    .build());
        });
        SecCompanyTickerReferenceClient client = SecCompanyTickerReferenceApiClient.create(
                builder.defaultHeader(HttpHeaders.USER_AGENT, "StockTokenDesk/test"), new ObjectMapper(),
                URI.create("https://sec.test/files/company_tickers.json"));

        java.util.List<SecCompanyTickerReference> references = client.fetch();

        assertEquals(2, references.size());
        assertEquals(new SecCompanyTickerReference("0000320193", "AAPL", "Apple Inc."), references.getFirst());
        assertEquals(new SecCompanyTickerReference("0001315098", "RBLX", "Roblox Corporation"), references.get(1));
    }
}
