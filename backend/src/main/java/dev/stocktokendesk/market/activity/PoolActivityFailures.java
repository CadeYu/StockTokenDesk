package dev.stocktokendesk.market.activity;

import dev.stocktokendesk.api.ApiErrorCode;
import dev.stocktokendesk.api.ApiFailure;
import org.springframework.http.HttpStatus;

final class PoolActivityFailures {
    private static final String UNSUPPORTED_MARKET_IDENTITY = "Unsupported market identity";
    private static final String INDEXED_ACTIVITY_UNAVAILABLE = "Indexed pool activity unavailable";
    private static final String IDENTITY_DIAGNOSTIC = "activity.identity";
    private static final String WINDOW_DIAGNOSTIC = "activity.window";
    private static final String REPOSITORY_DIAGNOSTIC = "activity.repository";
    private static final String LATEST_CHAIN_BLOCK_TIME_UNAVAILABLE = "Unable to read the latest chain block time";

    private PoolActivityFailures() {
    }

    static ApiFailure unsupportedMarketIdentity() {
        return new ApiFailure(HttpStatus.BAD_REQUEST, ApiErrorCode.INVALID_TOKEN.value(),
                UNSUPPORTED_MARKET_IDENTITY, IDENTITY_DIAGNOSTIC, null);
    }

    static ApiFailure invalidWindow(IllegalArgumentException cause) {
        return new ApiFailure(HttpStatus.BAD_REQUEST, ApiErrorCode.INVALID_WINDOW.value(),
                "Choose " + PoolActivityWindow.supportedLabels(), WINDOW_DIAGNOSTIC, cause);
    }

    static IllegalStateException latestChainBlockTimeUnavailable(Exception cause) {
        return new IllegalStateException(LATEST_CHAIN_BLOCK_TIME_UNAVAILABLE, cause);
    }

    static ApiFailure repositoryUnavailable(RuntimeException cause) {
        return new ApiFailure(HttpStatus.SERVICE_UNAVAILABLE, ApiErrorCode.POOL_ACTIVITY_UNAVAILABLE.value(),
                INDEXED_ACTIVITY_UNAVAILABLE, REPOSITORY_DIAGNOSTIC, cause);
    }
}
