package dev.stocktokendesk.market.poolindex;

final class PoolIndexFailures {
    private static final String INVALID_BLOCK_RANGE = "Invalid block range";

    private PoolIndexFailures() {
    }

    static IllegalArgumentException invalidBlockRange() {
        return new IllegalArgumentException(INVALID_BLOCK_RANGE);
    }
}
