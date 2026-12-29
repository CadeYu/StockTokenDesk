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
    static final String UNEXPECTED_LOG_ADDRESS = "unexpected log address";
    static final String REMOVED_LOG = "removed log";
    static final String INVALID_TOPICS = "invalid topics";
    static final String INVALID_TOPIC = "invalid topic";
    static final String UNEXPECTED_LOG_TOPICS = "unexpected log topics";
    static final String UNEXPECTED_V4_POOL_ID = "unexpected v4 pool id";

    private PoolLogValidationMessages() {
    }
}
