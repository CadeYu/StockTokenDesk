package dev.stocktokendesk.market.activity;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.URI;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.http.HttpHeaders;
import org.springframework.web.reactive.function.client.WebClient;

@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(name = "GOLDSKY_POOL_ACTIVITY_ENABLED", havingValue = "true")
class GoldskyActivityConfiguration {
    @Bean
    GoldskyPoolActivityClient goldskyPoolActivityClient(Environment environment, WebClient.Builder builder,
                                                         ObjectMapper objectMapper) {
        String endpointValue = required(environment, "GOLDSKY_SUBGRAPH_URL");
        String query = required(environment, "GOLDSKY_POOL_ACTIVITY_QUERY");
        URI endpoint = parseEndpoint(endpointValue);
        String apiKey = environment.getProperty("GOLDSKY_SUBGRAPH_API_KEY", "").trim();
        WebClient.Builder configuredBuilder = builder.clone();
        if (!apiKey.isEmpty()) {
            configuredBuilder.defaultHeader(HttpHeaders.AUTHORIZATION, "Bearer " + apiKey);
        }
        return GoldskyPoolActivityClient.create(configuredBuilder, objectMapper, endpoint, query);
    }

    private static String required(Environment environment, String name) {
        String value = environment.getProperty(name, "").trim();
        if (value.isEmpty()) {
            throw new IllegalStateException(name + " must be configured when Goldsky pool activity is enabled");
        }
        return value;
    }

    private static URI parseEndpoint(String value) {
        URI endpoint;
        try {
            endpoint = URI.create(value);
        } catch (IllegalArgumentException invalid) {
            throw new IllegalStateException("GOLDSKY_SUBGRAPH_URL must be a valid URI", invalid);
        }
        String scheme = endpoint.getScheme();
        if (!("https".equalsIgnoreCase(scheme) || "http".equalsIgnoreCase(scheme))
                || endpoint.getHost() == null) {
            throw new IllegalStateException("GOLDSKY_SUBGRAPH_URL must use an HTTP or HTTPS host");
        }
        return endpoint;
    }
}
