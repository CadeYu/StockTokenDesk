package dev.stocktokendesk.market.quote;

import dev.stocktokendesk.api.ApiErrorCode;
import dev.stocktokendesk.api.ApiFailure;
import java.io.IOException;
import org.springframework.http.HttpStatus;

final class QuoteFailures {
    private QuoteFailures() {
    }

    static ApiFailure rpcNotConfigured(String protocol) {
        return new ApiFailure(HttpStatus.SERVICE_UNAVAILABLE, ApiErrorCode.QUOTE_RPC_NOT_CONFIGURED.value(),
                "Quote RPC is not configured", protocol + ".rpc.not_configured", null);
    }

    static ApiFailure sourceUnavailable(String protocol, IOException failure) {
        return new ApiFailure(HttpStatus.SERVICE_UNAVAILABLE, ApiErrorCode.QUOTE_SOURCE_UNAVAILABLE.value(),
                "Quote source unavailable", protocol + "." + SourceFailure.diagnostic(failure), failure);
    }
}
