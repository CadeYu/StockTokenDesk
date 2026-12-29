package dev.stocktokendesk.market.quote;

import dev.stocktokendesk.api.ApiErrorCode;
import dev.stocktokendesk.api.ApiFailure;
import dev.stocktokendesk.api.ApiMessages;
import java.io.IOException;
import org.springframework.http.HttpStatus;

final class QuoteFailures {
    private QuoteFailures() {}

    enum RequestError {
        INVALID_SLIPPAGE(HttpStatus.BAD_REQUEST, ApiErrorCode.INVALID_SLIPPAGE,
                QuoteMessages.INVALID_SLIPPAGE, QuoteDiagnostics.INVALID_SLIPPAGE),
        INVALID_AMOUNT(HttpStatus.BAD_REQUEST, ApiErrorCode.INVALID_AMOUNT,
                QuoteMessages.INVALID_AMOUNT, QuoteDiagnostics.INVALID_AMOUNT),
        AMOUNT_OUT_OF_RANGE(HttpStatus.BAD_REQUEST, ApiErrorCode.INVALID_AMOUNT,
                QuoteMessages.AMOUNT_OUT_OF_RANGE, QuoteDiagnostics.AMOUNT_OUT_OF_RANGE),
        INVALID_TOKEN(HttpStatus.BAD_REQUEST, ApiErrorCode.INVALID_TOKEN,
                ApiMessages.INVALID_TOKEN_IDENTITY, QuoteDiagnostics.INVALID_TOKEN),
        UNSUPPORTED_PROTOCOL(HttpStatus.BAD_REQUEST, ApiErrorCode.UNSUPPORTED_PROTOCOL,
                QuoteMessages.UNSUPPORTED_PROTOCOL, QuoteDiagnostics.UNSUPPORTED_PROTOCOL),
        INVALID_POOL(HttpStatus.BAD_REQUEST, ApiErrorCode.INVALID_POOL,
                QuoteMessages.INVALID_POOL_IDENTITY, QuoteDiagnostics.INVALID_POOL),
        UNSUPPORTED_POOL(HttpStatus.NOT_FOUND, ApiErrorCode.UNSUPPORTED_POOL,
                QuoteMessages.UNSUPPORTED_POOL, QuoteDiagnostics.UNSUPPORTED_POOL);

        private final HttpStatus status;
        private final ApiErrorCode code;
        private final String detail;
        private final String diagnostic;

        RequestError(HttpStatus status, ApiErrorCode code, String detail, String diagnostic) {
            this.status = status;
            this.code = code;
            this.detail = detail;
            this.diagnostic = diagnostic;
        }

        ApiFailure failure() {
            return new ApiFailure(status, code.value(), detail, diagnostic, null);
        }
    }

    static ApiFailure rpcNotConfigured(UniswapProtocol protocol) {
        return new ApiFailure(HttpStatus.SERVICE_UNAVAILABLE, ApiErrorCode.QUOTE_RPC_NOT_CONFIGURED.value(),
                QuoteMessages.QUOTE_RPC_NOT_CONFIGURED, protocol.wireName() + QuoteDiagnostics.RPC_NOT_CONFIGURED, null);
    }

    static ApiFailure fromSource(UniswapProtocol protocol, IOException failure) {
        if (failure instanceof V3Quoter.QuoteUnavailable cause) return unavailable(cause);
        if (failure instanceof V4Quoter.QuoteUnavailable cause) return unavailable(cause);
        return new ApiFailure(HttpStatus.SERVICE_UNAVAILABLE, ApiErrorCode.QUOTE_SOURCE_UNAVAILABLE.value(),
                QuoteMessages.QUOTE_SOURCE_UNAVAILABLE, protocol.wireName() + "." + SourceFailure.diagnostic(failure), failure);
    }

    static ApiFailure roundedZero(UniswapProtocol protocol) {
        return new ApiFailure(HttpStatus.UNPROCESSABLE_ENTITY, ApiErrorCode.MINIMUM_OUTPUT_ROUNDS_TO_ZERO.value(),
                QuoteMessages.MINIMUM_OUTPUT_ROUNDED_ZERO, protocol.wireName() + QuoteDiagnostics.MINIMUM_OUTPUT_ROUNDED_ZERO, null);
    }

    static ApiFailure observeOnlyPool() {
        return new ApiFailure(HttpStatus.UNPROCESSABLE_ENTITY, ApiErrorCode.QUOTE_NOT_SUPPORTED.value(),
                QuoteMessages.OBSERVE_ONLY_POOL, UniswapProtocol.V4.wireName() + QuoteDiagnostics.OBSERVE_ONLY_POOL, null);
    }

    private static ApiFailure unavailable(V3Quoter.QuoteUnavailable cause) {
        return new ApiFailure(HttpStatus.UNPROCESSABLE_ENTITY, ApiErrorCode.QUOTE_UNAVAILABLE_FOR_AMOUNT.value(),
                QuoteMessages.NO_FULL_EXACT_INPUT_QUOTE, UniswapProtocol.V3.wireName() + QuoteDiagnostics.QUOTER + cause.reason, cause);
    }

    private static ApiFailure unavailable(V4Quoter.QuoteUnavailable cause) {
        return new ApiFailure(HttpStatus.UNPROCESSABLE_ENTITY, ApiErrorCode.INSUFFICIENT_LIQUIDITY.value(),
                cause.reason(), UniswapProtocol.V4.wireName() + QuoteDiagnostics.INSUFFICIENT_LIQUIDITY, cause);
    }
}
