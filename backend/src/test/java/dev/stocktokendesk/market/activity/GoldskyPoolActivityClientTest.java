package dev.stocktokendesk.market.activity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.fasterxml.jackson.databind.ObjectMapper;
import dev.stocktokendesk.http.ProviderHttp;
import java.io.IOException;
import java.net.URI;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.web.reactive.function.client.ClientResponse;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

class GoldskyPoolActivityClientTest {
    private static final ObjectMapper JSON = new ObjectMapper();
    private static final URI ENDPOINT = URI.create("https://goldsky.test/graphql");
    private static final String QUERY = "query Swaps { swaps { id poolId protocol timestamp blockNumber settlementAmountRaw } _meta { block { number timestamp } } }";
    private static final PoolActivityQuery REQUEST = new PoolActivityQuery(4663, "0xToken", List.of("0xPool"),
            Instant.parse("2026-12-24T00:00:00Z"), Instant.parse("2026-12-24T01:00:00Z"), 3600);

    @Test
    void parsesStandardSwapEntitiesAndMeta() throws Exception {
        GoldskyPoolActivityClient client = client("""
                {
                  "data": {
                    "swaps": [
                      {"id": "0xswap-1", "poolId": "0xPool", "protocol": "V4", "timestamp": 1798073940, "blockNumber": 145631520, "settlementAmountRaw": "42"}
                    ],
                    "_meta": {"block": {"number": 145631520, "timestamp": 1798073940}}
                  }
                }
                """);

        GoldskyPoolActivityResult result = client.fetch(REQUEST);

        assertEquals("GOLDSKY", result.source());
        assertEquals(145631520L, result.lastIndexedBlock());
        assertEquals(Instant.ofEpochSecond(1798073940), result.lastIndexedAt());
        assertEquals("0xswap-1", result.swaps().getFirst().id());
        assertEquals("0xPool", result.swaps().getFirst().poolId());
        assertEquals("42", result.swaps().getFirst().settlementAmountRaw());
    }

    @Test
    void rejectsGraphQlErrors() {
        GoldskyPoolActivityClient client = client("""
                {
                  "errors": [{"message": "query rejected"}],
                  "data": null
                }
                """);

        IOException failure = assertThrows(IOException.class, () -> client.fetch(REQUEST));

        assertEquals("Goldsky GraphQL response contains errors", failure.getMessage());
    }

    @Test
    void rejectsMalformedResultData() {
        GoldskyPoolActivityClient client = client("""
                {
                  "data": {
                    "swaps": [],
                    "_meta": {"block": {"number": "not-a-number", "timestamp": 1798073940}}
                  }
                }
                """);

        IOException failure = assertThrows(IOException.class, () -> client.fetch(REQUEST));

        assertEquals("Goldsky GraphQL response has an invalid shape", failure.getMessage());
    }

    @Test
    void preservesRawAmountsBeyondJavaScriptSafeInteger() throws Exception {
        GoldskyPoolActivityClient client = client("""
                {
                  "data": {
                    "swaps": [
                      {"id": "0xswap-1", "poolId": "0xPool", "protocol": "V3", "timestamp": 1798073940, "blockNumber": 145631520, "settlementAmountRaw": "9007199254740993"}
                    ],
                    "_meta": {"block": {"number": 145631520, "timestamp": 1798073940}}
                  }
                }
                """);

        GoldskyPoolActivityResult result = client.query(REQUEST);

        assertEquals("9007199254740993", result.swaps().getFirst().settlementAmountRaw());
    }

    @Test
    void sendsConfiguredBearerTokenWithoutChangingTheGraphQlPayload() throws Exception {
        AtomicReference<HttpHeaders> capturedHeaders = new AtomicReference<>();
        WebClient.Builder builder = WebClient.builder()
                .defaultHeader(HttpHeaders.AUTHORIZATION, "Bearer test-token")
                .exchangeFunction(request -> {
                    capturedHeaders.set(request.headers());
                    return Mono.just(ClientResponse.create(HttpStatus.OK)
                            .header(HttpHeaders.CONTENT_TYPE, "application/json")
                            .body("{\"data\":{\"swaps\":[],\"_meta\":{\"block\":{\"number\":1,\"timestamp\":1798073940}}}}")
                            .build());
                });
        GoldskyPoolActivityClient client = GoldskyPoolActivityClient.create(builder, JSON, ENDPOINT, QUERY);

        client.fetch(REQUEST);

        assertEquals(List.of("Bearer test-token"), capturedHeaders.get().get(HttpHeaders.AUTHORIZATION));
    }

    @Test
    void propagatesProviderHttpFailure() {
        WebClient.Builder builder = WebClient.builder().exchangeFunction(request -> Mono.just(
                ClientResponse.create(HttpStatus.TOO_MANY_REQUESTS).body("rate limited").build()));
        GoldskyPoolActivityClient client = GoldskyPoolActivityClient.create(builder, JSON, ENDPOINT, QUERY);

        ProviderHttp.Failure failure = assertThrows(ProviderHttp.Failure.class, () -> client.fetch(REQUEST));

        assertEquals("http_rate_limited", failure.reason());
        assertEquals("Provider HTTP status 429", failure.getMessage());
    }

    private static GoldskyPoolActivityClient client(String response) {
        WebClient.Builder builder = WebClient.builder().exchangeFunction(request -> Mono.just(
                ClientResponse.create(HttpStatus.OK)
                        .header(HttpHeaders.CONTENT_TYPE, "application/json")
                        .body(response)
                        .build()));
        return GoldskyPoolActivityClient.create(builder, JSON, ENDPOINT, QUERY);
    }
}
