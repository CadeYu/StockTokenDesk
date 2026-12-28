package dev.stocktokendesk.market.activity;

import com.fasterxml.jackson.databind.ObjectMapper;
import dev.stocktokendesk.cli.CliDiagnostics;
import dev.stocktokendesk.http.ProviderHttp;
import java.net.URI;
import org.springframework.http.HttpHeaders;
import org.springframework.web.reactive.function.client.WebClient;

public final class GoldskySchemaProbeCli {
    private GoldskySchemaProbeCli() {}

    public static void main(String[] args) {
        CliDiagnostics.run("goldsky schema probe", () -> {
            if (args.length != 0) {
                throw new IllegalArgumentException("Usage: GoldskySchemaProbeCli");
            }
            String endpointValue = required("GOLDSKY_SUBGRAPH_URL");
            URI endpoint = URI.create(endpointValue);
            String apiKey = System.getenv().getOrDefault("GOLDSKY_SUBGRAPH_API_KEY", "").trim();
            WebClient.Builder builder = WebClient.builder();
            if (!apiKey.isEmpty()) {
                builder.defaultHeader(HttpHeaders.AUTHORIZATION, "Bearer " + apiKey);
            }
            try {
                ObjectMapper objectMapper = new ObjectMapper();
                GoldskySchemaProbeResult result = GoldskySchemaProbe.create(builder, objectMapper, endpoint).probe();
                System.out.println(objectMapper.writerWithDefaultPrettyPrinter().writeValueAsString(result));
            } catch (ProviderHttp.Failure failure) {
                String status = failure.statusCode() == null ? "unknown" : failure.statusCode().toString();
                throw new IllegalStateException("Goldsky endpoint request failed: reason=" + failure.reason()
                        + ", status=" + status);
            }
        });
    }

    private static String required(String name) {
        String value = System.getenv().getOrDefault(name, "").trim();
        if (value.isEmpty()) {
            throw new IllegalArgumentException(name + " must be configured");
        }
        return value;
    }
}
