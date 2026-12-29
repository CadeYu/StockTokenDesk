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
    String EMPTY_VALUE = "";
    String ACCOUNT_FIELD = "account";
    String CHAIN_ID_FIELD = "chainId";
    String ELIGIBLE_FIELD = "eligible";
    String EXPIRES_AT_FIELD = "expiresAt";
    int CONNECT_TIMEOUT_SECONDS = 3;
    int REQUEST_TIMEOUT_SECONDS = 5;
    int MAX_RESPONSE_BYTES = 64 * 1024;

    enum FailureReason {
        INVALID_JSON("invalid_json"),
        INVALID_RESPONSE("invalid_response"),
        ACCOUNT_MISMATCH("account_mismatch"),
        CHAIN_MISMATCH("chain_mismatch"),
        INSUFFICIENT_VALIDITY("insufficient_validity");

        private final String code;

        FailureReason(String code) {
            this.code = code;
        }
    }

    void require(String account, long deadline) throws IOException;

    static AccountEligibility configured(Environment env, WebClient.Builder builder) {
        URI uri;
        try {
            uri = URI.create(env.getProperty(ELIGIBILITY_URL_PROPERTY, EMPTY_VALUE));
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
            ObjectNode payload = MarketRpc.JSON.createObjectNode().put(CHAIN_ID_FIELD, MAINNET_ID)
                    .put(ACCOUNT_FIELD, account);
            byte[] response = ProviderHttp.await(client.check(uri, payload.toString()), Duration.ofSeconds(REQUEST_TIMEOUT_SECONDS));
            try {
                validate(MarketRpc.JSON.readTree(response), account, deadline);
            } catch (JsonProcessingException malformed) {
                throw unavailable(FailureReason.INVALID_JSON);
            }
        };
    }

    static void validate(JsonNode decision, String account, long deadline) throws IOException {
        if (decision == null || !decision.path(ACCOUNT_FIELD).isTextual()
                || !decision.path(CHAIN_ID_FIELD).isIntegralNumber() || !decision.path(CHAIN_ID_FIELD).canConvertToInt()
                || !decision.path(ELIGIBLE_FIELD).isBoolean() || !decision.path(EXPIRES_AT_FIELD).isIntegralNumber()
                || !decision.path(EXPIRES_AT_FIELD).canConvertToLong()) {
            throw unavailable(FailureReason.INVALID_RESPONSE);
        }
        if (!account.equalsIgnoreCase(decision.get(ACCOUNT_FIELD).textValue())) throw unavailable(FailureReason.ACCOUNT_MISMATCH);
        if (decision.get(CHAIN_ID_FIELD).intValue() != MAINNET_ID) throw unavailable(FailureReason.CHAIN_MISMATCH);
        if (!decision.get(ELIGIBLE_FIELD).booleanValue()) {
            throw new ApiFailure(HttpStatus.FORBIDDEN, ApiErrorCode.ACCOUNT_INELIGIBLE.value(), "Account is ineligible", "eligibility.decision.denied", null);
        }
        if (decision.get(EXPIRES_AT_FIELD).longValue() < deadline) throw unavailable(FailureReason.INSUFFICIENT_VALIDITY);
    }
    private static ApiFailure unavailable(FailureReason reason) {
        return new ApiFailure(HttpStatus.SERVICE_UNAVAILABLE, ApiErrorCode.ELIGIBILITY_UNAVAILABLE.value(), "Mainnet execution checks unavailable",
                "eligibility.decision." + reason.code, null);
    }
}
