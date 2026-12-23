package dev.stocktokendesk.catalog;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.net.URI;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.web.reactive.function.client.ClientResponse;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

class SecMutualFundReferenceApiClientTest {
    @Test
    void parsesAndSortsMutualFundReferenceRows() throws Exception {
        WebClient.Builder builder = WebClient.builder().exchangeFunction(request -> Mono.just(ClientResponse.create(HttpStatus.OK)
                .header(HttpHeaders.CONTENT_TYPE, "application/json")
                .body("""
                        {"data":[
                          [2110,"S000009184","C000024954","LACAX"],
                          [36405,"S000002848","C000007808","VTI"],
                          [1100663,"S000068768","C000219740","SGOV"]
                        ]}
                        """)
                .build()));
        SecMutualFundReferenceClient client = SecMutualFundReferenceApiClient.create(
                builder, new ObjectMapper(), URI.create("https://sec.test/files/company_tickers_mf.json"));

        List<SecMutualFundReference> references = client.fetch();

        assertEquals(List.of(
                new SecMutualFundReference("0000002110", "S000009184", "C000024954", "LACAX"),
                new SecMutualFundReference("0001100663", "S000068768", "C000219740", "SGOV"),
                new SecMutualFundReference("0000036405", "S000002848", "C000007808", "VTI")
        ), references);
    }

    @Test
    void rejectsResponseWithoutDataArray() throws Exception {
        WebClient.Builder builder = WebClient.builder().exchangeFunction(request -> Mono.just(ClientResponse.create(HttpStatus.OK)
                .header(HttpHeaders.CONTENT_TYPE, "application/json")
                .body("{\"data\":{}}")
                .build()));
        SecMutualFundReferenceClient client = SecMutualFundReferenceApiClient.create(
                builder, new ObjectMapper(), URI.create("https://sec.test/files/company_tickers_mf.json"));

        assertThrows(IOException.class, client::fetch);
    }
}
