package dev.stocktokendesk.market.index;

final class PoolLogValidationMessages {
    static final String PROTOCOL_REQUIRED = "Pool protocol must not be null";
    static final String PROTOCOL_VALUE_REQUIRED = "Pool protocol must not be blank";
    static final String UNSUPPORTED_PROTOCOL_PREFIX = "Unsupported pool protocol: ";
    static final String INVALID_RAW_LOG = "Invalid raw pool log";
    static final String INVALID_LOG_QUERY = "Invalid pool log query";
    static final String UNEXPECTED_SWAP_LOG_PREFIX = "Unexpected Uniswap ";
    static final String SWAP_LOG_SUFFIX = " Swap log";
    static final String INVALID_SWAP_DATA = "Invalid Swap data length";

    private PoolLogValidationMessages() {
    }
}
