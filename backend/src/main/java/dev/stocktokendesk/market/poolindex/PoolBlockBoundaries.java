package dev.stocktokendesk.market.poolindex;

final class PoolBlockBoundaries {
    static final long BLOCK_DISTANCE = 1L;
    static final long UNBOUNDED_BLOCK = Long.MAX_VALUE;

    private PoolBlockBoundaries() {
    }

    static long after(long height) {
        return height + BLOCK_DISTANCE;
    }

    static long before(long height) {
        return height - BLOCK_DISTANCE;
    }

    static boolean isUnbounded(long height) {
        return height == UNBOUNDED_BLOCK;
    }
}
