package dev.stocktokendesk.market.execution;

import dev.stocktokendesk.api.ApiErrorCode;
import dev.stocktokendesk.api.ApiFailure;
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

@FunctionalInterface
interface AccountEligibility {
    String ELIGIBILITY_URL_PROPERTY = "MAINNET_ELIGIBILITY_URL";
    String HTTPS_SCHEME = "https";
    int CONNECT_TIMEOUT_SECONDS = 3;
    int REQUEST_TIMEOUT_SECONDS = 5;
    int MAX_RESPONSE_BYTES = 64 * 1024;

    void require(String account, long deadline) throws IOException;

    static AccountEligibility configured(Environment env, WebClient.Builder builder) {
        URI uri;
        try {
            uri = URI.create(env.getProperty(ELIGIBILITY_URL_PROPERTY, ""));
        } catch (IllegalArgumentException invalid) {
            return null;
        }
        if (!HTTPS_SCHEME.equalsIgnoreCase(uri.getScheme()) || uri.getHost() == null || uri.getUserInfo() != null
                || uri.getFragment() != null) return null;
        return remote(uri, builder);
    }

    static AccountEligibility remote(URI uri, WebClient.Builder builder) {
        EligibilityHttpClient client = ProviderHttp.create(EligibilityHttpClient.class, builder,
                Duration.ofSeconds(CONNECT_TIMEOUT_SECONDS), MAX_RESPONSE_BYTES);
        return (account, deadline) -> {
            ObjectNode payload = MarketRpc.JSON.createObjectNode().put("chainId", MAINNET_ID).put("account", account);
            byte[] response = ProviderHttp.await(client.check(uri, payload.toString()), Duration.ofSeconds(REQUEST_TIMEOUT_SECONDS));
            try {
                validate(MarketRpc.JSON.readTree(response), account, deadline);
            } catch (JsonProcessingException malformed) {
                throw unavailable("invalid_json");
            }
        };
    }

    static void validate(JsonNode decision, String account, long deadline) throws IOException {
        if (decision == null || !decision.path("account").isTextual()
                || !decision.path("chainId").isIntegralNumber() || !decision.path("chainId").canConvertToInt()
                || !decision.path("eligible").isBoolean() || !decision.path("expiresAt").isIntegralNumber()
                || !decision.path("expiresAt").canConvertToLong()) {
            throw unavailable("invalid_response");
        }
        if (!account.equalsIgnoreCase(decision.get("account").textValue())) throw unavailable("account_mismatch");
        if (decision.get("chainId").intValue() != MAINNET_ID) throw unavailable("chain_mismatch");
        if (!decision.get("eligible").booleanValue()) {
            throw new ApiFailure(HttpStatus.FORBIDDEN, ApiErrorCode.ACCOUNT_INELIGIBLE.value(), "Account is ineligible", "eligibility.decision.denied", null);
        }
        if (decision.get("expiresAt").longValue() < deadline) throw unavailable("insufficient_validity");
    }
    private static ApiFailure unavailable(String reason) {
        return new ApiFailure(HttpStatus.SERVICE_UNAVAILABLE, ApiErrorCode.ELIGIBILITY_UNAVAILABLE.value(), "Mainnet execution checks unavailable",
                "eligibility.decision." + reason, null);
    }
}
