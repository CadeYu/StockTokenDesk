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
    private static final String QUERY = "query PoolActivity($chainId: Int!) { poolActivity }";
    private static final PoolActivityQuery REQUEST = new PoolActivityQuery(4663, "0xToken", List.of("0xPool"),
            Instant.parse("2026-12-24T00:00:00Z"), Instant.parse("2026-12-24T01:00:00Z"), 3600);

    @Test
    void parsesValidGraphQlResponse() throws Exception {
        GoldskyPoolActivityClient client = client("""
                {
                  "data": {
                    "poolActivity": {
                      "source": "GOLDSKY",
                      "lastIndexedBlock": 145631520,
                      "lastIndexedAt": "2026-12-24T00:59:00Z",
                      "pools": [
                        {"poolId": "0xPool", "volumeRaw": ["42"], "swapCount": [2]}
                      ],
                      "coverage": [true]
                    }
                  }
                }
                """);

        GoldskyPoolActivityResult result = client.fetch(REQUEST);

        assertEquals("GOLDSKY", result.source());
        assertEquals(145631520L, result.lastIndexedBlock());
        assertEquals(Instant.parse("2026-12-24T00:59:00Z"), result.lastIndexedAt());
        assertEquals(List.of("0xPool"), result.pools().stream()
                .map(GoldskyPoolActivityResult.Pool::poolId).toList());
        assertEquals(List.of(true), result.coverage());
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
                    "poolActivity": {
                      "source": "GOLDSKY",
                      "lastIndexedBlock": "145631520",
                      "lastIndexedAt": "2026-12-24T00:59:00Z",
                      "pools": [],
                      "coverage": [true]
                    }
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
                    "poolActivity": {
                      "source": "GOLDSKY",
                      "lastIndexedBlock": 145631520,
                      "lastIndexedAt": "2026-12-24T00:59:00Z",
                      "pools": [
                        {"poolId": "0xPool", "volumeRaw": ["9007199254740993"], "swapCount": [1]}
                      ],
                      "coverage": [true]
                    }
                  }
                }
                """);

        GoldskyPoolActivityResult result = client.query(REQUEST);

        assertEquals("9007199254740993", result.pools().getFirst().volumeRaw().getFirst());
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
                            .body("{\"data\":{\"poolActivity\":{\"source\":\"GOLDSKY\",\"lastIndexedBlock\":1,\"lastIndexedAt\":\"2026-12-24T00:59:00Z\",\"pools\":[],\"coverage\":[]}}}")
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
