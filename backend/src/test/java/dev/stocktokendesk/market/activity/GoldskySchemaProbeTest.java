package dev.stocktokendesk.market.activity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.URI;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.reactive.function.client.ClientResponse;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

class GoldskySchemaProbeTest {
    @Test
    void discoversRootFieldsTypesAndIndexedBlockWithoutAssumingPoolEntities() throws Exception {
        AtomicInteger requests = new AtomicInteger();
        WebClient.Builder builder = WebClient.builder().exchangeFunction(request -> {
            int call = requests.incrementAndGet();
            String body = call == 1 ? """
                    {"data":{"__schema":{"queryType":{"fields":[{"name":"_meta"},{"name":"pool"}]},"types":[{"name":"Pool","kind":"OBJECT","fields":[{"name":"id"},{"name":"swaps"}]},{"name":"String","kind":"SCALAR","fields":null}]}}}
                    """ : """
                    {"data":{"_meta":{"block":{"number":145631520,"timestamp":1798073940,"hash":"0xabc"},"deployment":"QmDeployment"}}}
                    """;
            return Mono.just(ClientResponse.create(HttpStatus.OK).body(body).build());
        });

        GoldskySchemaProbeResult result = GoldskySchemaProbe.create(builder, new ObjectMapper(),
                URI.create("https://goldsky.test/graphql")).probe();

        assertEquals(java.util.List.of("_meta", "pool"), result.queryRootFields());
        assertEquals("Pool", result.types().stream().filter(type -> type.name().equals("Pool")).findFirst().orElseThrow().name());
        assertNotNull(result.meta());
        assertEquals(145631520L, result.meta().blockNumber());
        assertEquals("QmDeployment", result.meta().deployment());
        assertEquals(2, requests.get());
    }

    @Test
    void reportsMissingMetaWithoutTreatingItAsAnActivitySchema() throws Exception {
        WebClient.Builder builder = WebClient.builder().exchangeFunction(request -> Mono.just(ClientResponse.create(HttpStatus.OK)
                .body("{\"data\":{\"__schema\":{\"queryType\":{\"fields\":[{\"name\":\"token\"}]},\"types\":[]}}}")
                .build()));

        GoldskySchemaProbeResult result = GoldskySchemaProbe.create(builder, new ObjectMapper(),
                URI.create("https://goldsky.test/graphql")).probe();

        assertEquals(java.util.List.of("token"), result.queryRootFields());
        assertEquals(null, result.meta());
        assertEquals("The schema does not expose the standard _meta field", result.metaError());
    }
}
