package dev.stocktokendesk.market.execution;

import static dev.stocktokendesk.RobinhoodChain.MAINNET_ID;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import dev.stocktokendesk.http.ProviderHttp;
import dev.stocktokendesk.market.rpc.MarketRpc;
import java.io.IOException;
import java.net.URI;
import java.time.Duration;
import org.springframework.core.env.Environment;
import org.springframework.http.HttpStatus;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.server.ResponseStatusException;

@FunctionalInterface
interface AccountEligibility {
    void require(String account, long deadline) throws IOException;

    static AccountEligibility configured(Environment env, WebClient.Builder builder) {
        URI uri;
        try {
            uri = URI.create(env.getProperty("MAINNET_ELIGIBILITY_URL", ""));
        } catch (IllegalArgumentException invalid) {
            return null;
        }
        if (!"https".equalsIgnoreCase(uri.getScheme()) || uri.getHost() == null || uri.getUserInfo() != null
                || uri.getFragment() != null) return null;
        return remote(uri, builder);
    }

    static AccountEligibility remote(URI uri, WebClient.Builder builder) {
        EligibilityHttpClient client = ProviderHttp.create(EligibilityHttpClient.class, builder,
                Duration.ofSeconds(3), 64 * 1024);
        return (account, deadline) -> {
            ObjectNode payload = MarketRpc.JSON.createObjectNode().put("chainId", MAINNET_ID).put("account", account);
            byte[] response = ProviderHttp.await(client.check(uri, payload.toString()), Duration.ofSeconds(5));
            try {
                validate(MarketRpc.JSON.readTree(response), account, deadline);
            } catch (JsonProcessingException malformed) {
                throw new IOException("Invalid eligibility response");
            }
        };
    }

    static void validate(JsonNode decision, String account, long deadline) throws IOException {
        if (decision == null || !account.equalsIgnoreCase(decision.path("account").textValue())
                || !decision.path("chainId").isIntegralNumber() || !decision.path("chainId").canConvertToInt()
                || decision.path("chainId").intValue() != MAINNET_ID || !decision.path("eligible").isBoolean()
                || !decision.path("expiresAt").isIntegralNumber() || !decision.path("expiresAt").canConvertToLong()) {
            throw new IOException("Invalid eligibility response");
        }
        if (!decision.get("eligible").booleanValue()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Account is ineligible");
        }
        if (decision.get("expiresAt").longValue() < deadline) throw new IOException("Eligibility does not cover plan deadline");
    }
}
