package dev.stocktokendesk.market.activity;

import com.fasterxml.jackson.databind.ObjectMapper;
import dev.stocktokendesk.cli.CliDiagnostics;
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
            GoldskySchemaProbeResult result = GoldskySchemaProbe.create(builder, new ObjectMapper(), endpoint).probe();
            System.out.println(new ObjectMapper().writerWithDefaultPrettyPrinter().writeValueAsString(result));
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
