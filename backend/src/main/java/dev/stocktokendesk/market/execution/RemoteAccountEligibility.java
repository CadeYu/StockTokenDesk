package dev.stocktokendesk.market.execution;

import static dev.stocktokendesk.RobinhoodChain.MAINNET_ID;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import dev.stocktokendesk.api.ApiErrorCode;
import dev.stocktokendesk.api.ApiFailure;
import dev.stocktokendesk.http.ProviderHttp;
import dev.stocktokendesk.market.rpc.MarketRpc;
import java.io.IOException;
import java.net.URI;
import org.springframework.http.HttpStatus;
import org.springframework.web.reactive.function.client.WebClient;

final class RemoteAccountEligibility implements AccountEligibility {
    private static final String ACCOUNT_FIELD = "account";
    private static final String CHAIN_ID_FIELD = "chainId";
    private static final String ELIGIBLE_FIELD = "eligible";
    private static final String EXPIRES_AT_FIELD = "expiresAt";

    private final URI endpoint;
    private final EligibilityHttpClient client;

    RemoteAccountEligibility(URI endpoint, WebClient.Builder builder) {
        this.endpoint = endpoint;
        this.client = ProviderHttp.create(EligibilityHttpClient.class, builder,
                AccountEligibilityDefaults.CONNECT_TIMEOUT, AccountEligibilityDefaults.MAX_RESPONSE_BYTES);
    }

    @Override
    public void require(String account, long deadline) throws IOException {
        ObjectNode payload = MarketRpc.JSON.createObjectNode().put(CHAIN_ID_FIELD, MAINNET_ID)
                .put(ACCOUNT_FIELD, account);
        byte[] response = ProviderHttp.await(client.check(endpoint, payload.toString()),
                AccountEligibilityDefaults.REQUEST_TIMEOUT);
        try {
            validate(MarketRpc.JSON.readTree(response), account, deadline);
        } catch (JsonProcessingException malformed) {
            throw unavailable(FailureReason.INVALID_JSON);
        }
    }

    static void validate(JsonNode decision, String account, long deadline) throws IOException {
        if (decision == null || !decision.path(ACCOUNT_FIELD).isTextual()
                || !decision.path(CHAIN_ID_FIELD).isIntegralNumber() || !decision.path(CHAIN_ID_FIELD).canConvertToInt()
                || !decision.path(ELIGIBLE_FIELD).isBoolean() || !decision.path(EXPIRES_AT_FIELD).isIntegralNumber()
                || !decision.path(EXPIRES_AT_FIELD).canConvertToLong()) {
            throw unavailable(FailureReason.INVALID_RESPONSE);
        }
        if (!account.equalsIgnoreCase(decision.get(ACCOUNT_FIELD).textValue())) {
            throw unavailable(FailureReason.ACCOUNT_MISMATCH);
        }
        if (decision.get(CHAIN_ID_FIELD).intValue() != MAINNET_ID) {
            throw unavailable(FailureReason.CHAIN_MISMATCH);
        }
        if (!decision.get(ELIGIBLE_FIELD).booleanValue()) {
            throw new ApiFailure(HttpStatus.FORBIDDEN, ApiErrorCode.ACCOUNT_INELIGIBLE.value(),
                    ExecutionFailureMessages.accountIneligible(), ExecutionDiagnostics.ELIGIBILITY_DENIED, null);
        }
        if (decision.get(EXPIRES_AT_FIELD).longValue() < deadline) {
            throw unavailable(FailureReason.INSUFFICIENT_VALIDITY);
        }
    }

    private static ApiFailure unavailable(FailureReason reason) {
        return new ApiFailure(HttpStatus.SERVICE_UNAVAILABLE, ApiErrorCode.ELIGIBILITY_UNAVAILABLE.value(),
                ExecutionFailureMessages.mainnetChecksUnavailable(), ExecutionDiagnostics.eligibilityDecision(reason.code), null);
    }

    private enum FailureReason {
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
}
