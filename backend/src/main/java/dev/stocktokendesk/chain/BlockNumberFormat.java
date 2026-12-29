package dev.stocktokendesk.chain;

public final class BlockNumberFormat {
    public static final long MIN_BLOCK_NUMBER = 0L;

    private BlockNumberFormat() {
    }

    public static boolean isValid(long value) {
        return value >= MIN_BLOCK_NUMBER;
    }
}
