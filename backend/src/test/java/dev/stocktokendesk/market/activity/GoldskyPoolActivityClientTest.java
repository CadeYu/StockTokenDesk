package dev.stocktokendesk.market.activity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.fasterxml.jackson.databind.ObjectMapper;
import dev.stocktokendesk.http.ProviderHttp;
import java.io.IOException;
import java.net.URI;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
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
    private static final String QUERY = "query Swaps($first: Int!, $skip: Int!) { swaps(first: $first, skip: $skip) { id poolId protocol timestamp blockNumber settlementAmountRaw } _meta { block { number timestamp } } }";
    private static final PoolActivityQuery REQUEST = new PoolActivityQuery(4663, "0xToken", List.of("0xPool"),
            Instant.parse("2026-12-24T00:00:00Z"), Instant.parse("2026-12-24T01:00:00Z"), 3600);

    @Test
    void requiresPaginationVariablesInTheConfiguredQuery() {
        WebClient.Builder builder = WebClient.builder();

        IllegalArgumentException failure = assertThrows(IllegalArgumentException.class,
                () -> GoldskyPoolActivityClient.create(builder, JSON, ENDPOINT, "query Swaps { swaps { id } }"));

        assertEquals("graphQlQuery must declare $first and $skip pagination variables", failure.getMessage());
    }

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

        PoolActivityResult result = client.fetch(REQUEST);

        assertEquals("GOLDSKY", result.source());
        assertEquals(145631520L, result.lastIndexedBlock());
        assertEquals(Instant.ofEpochSecond(1798073940), result.lastIndexedAt());
        assertEquals(PoolActivityFreshnessBasis.INDEXED_BLOCK, result.freshnessBasis());
        assertEquals("0xswap-1", result.swaps().getFirst().id());
        assertEquals("0xPool", result.swaps().getFirst().poolId());
        assertEquals("42", result.swaps().getFirst().settlementAmountRaw());
    }

    @Test
    void parsesRealGoldskyRobinhoodFixtureWithNullableMetaTimestamp() throws Exception {
        String response = new String(getClass().getResourceAsStream(
                "/market/goldsky/pool-activity-response.json").readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
        GoldskyPoolActivityClient client = client(response);

        PoolActivityResult result = client.fetch(REQUEST);

        assertEquals(112, result.swaps().size());
        assertEquals(589429L, result.lastIndexedBlock());
        assertEquals(Instant.ofEpochSecond(1782830696L), result.lastIndexedAt());
        assertEquals(PoolActivityFreshnessBasis.LATEST_SWAP, result.freshnessBasis());
        assertEquals("V3", result.swaps().stream().filter(swap -> swap.protocol().equals("V3")).findFirst()
                .orElseThrow().protocol());
        assertEquals("V4", result.swaps().stream().filter(swap -> swap.protocol().equals("V4")).findFirst()
                .orElseThrow().protocol());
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

        PoolActivityResult result = client.query(REQUEST);

        assertEquals("9007199254740993", result.swaps().getFirst().settlementAmountRaw());
    }

    @Test
    void fetchesAdditionalPagesWhenTheProviderReturnsAFullPage() throws Exception {
        AtomicInteger requests = new AtomicInteger();
        WebClient.Builder builder = WebClient.builder().exchangeFunction(request -> {
            int page = requests.getAndIncrement();
            String swaps = swapPage(page);
            String body = "{\"data\":{\"swaps\":" + swaps
                    + ",\"_meta\":{\"block\":{\"number\":145631520,\"timestamp\":1798073940}}}}";
            return Mono.just(ClientResponse.create(HttpStatus.OK)
                    .header(HttpHeaders.CONTENT_TYPE, "application/json")
                    .body(body)
                    .build());
        });
        GoldskyPoolActivityClient client = GoldskyPoolActivityClient.create(builder, JSON, ENDPOINT, QUERY);

        PoolActivityResult result = client.fetch(REQUEST);

        assertEquals(2, requests.get());
        assertEquals(1000, result.swaps().size());
    }

    private static String swapPage(int skip) {
        if (skip != 0) {
            return "[]";
        }
        StringBuilder swaps = new StringBuilder("[");
        for (int index = 0; index < 1000; index++) {
            if (index > 0) {
                swaps.append(',');
            }
            swaps.append("{\"id\":\"0xswap-").append(index)
                    .append("\",\"poolId\":\"0xPool\",\"protocol\":\"V4\",\"timestamp\":1798073940,")
                    .append("\"blockNumber\":145631520,\"settlementAmountRaw\":\"42\"}");
        }
        return swaps.append(']').toString();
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
