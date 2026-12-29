package dev.stocktokendesk.chain;

public final class UnixTimestampFormat {
    public static final long MIN_UNIX_TIMESTAMP = 0L;

    private UnixTimestampFormat() {
    }

    public static boolean isValid(long value) {
        return value >= MIN_UNIX_TIMESTAMP;
    }
}
