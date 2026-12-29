package dev.stocktokendesk.market.poolindex;

final class PoolRpcMessages {
    static final String NEGATIVE_BLOCK_HEIGHT = "negative block height";
    static final String UNEXPECTED_POOL = "unexpected pool";
    static final String UNEXPECTED_LOG_BLOCK = "unexpected log block";
    static final String DUPLICATE_LOG_INDEX = "duplicate block log index";
    static final String REMOVED_LOG = "missing or removed log";
    static final String UNEXPECTED_SWAP_TOPICS = "unexpected Swap topics";
    static final String INVALID_INDEXED_ADDRESS = "invalid indexed address";
    static final String INVALID_SWAP_DATA_LENGTH = "invalid Swap data length";
    static final String INVALID_SWAP_DATA_ENCODING = "invalid Swap data encoding";
    static final String INVALID_SWAP_ABI_PADDING = "invalid Swap ABI padding";

    private PoolRpcMessages() {
    }
}
