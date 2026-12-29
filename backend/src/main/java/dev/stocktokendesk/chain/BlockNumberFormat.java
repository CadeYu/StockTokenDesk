package dev.stocktokendesk.chain;

public final class BlockNumberFormat {
    public static final long MIN_BLOCK_NUMBER = 0L;
    public static final long BLOCK_DISTANCE = 1L;
    public static final long UNBOUNDED_BLOCK = Long.MAX_VALUE;

    private BlockNumberFormat() {
    }

    public static boolean isValid(long value) {
        return value >= MIN_BLOCK_NUMBER;
    }

    public static long after(long height) {
        return height + BLOCK_DISTANCE;
    }

    public static long before(long height) {
        return height - BLOCK_DISTANCE;
    }

    public static boolean isUnbounded(long height) {
        return height == UNBOUNDED_BLOCK;
    }
}
