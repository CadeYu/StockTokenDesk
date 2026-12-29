package dev.stocktokendesk.chain;

public final class EvmQuantityFormat {
    public static final String ZERO_QUANTITY = EvmAddressFormat.PREFIX + "0";

    private EvmQuantityFormat() {
    }

    public static String encode(long value) {
        if (value < 0) {
            throw new IllegalArgumentException("EVM quantity must not be negative");
        }
        return EvmAddressFormat.PREFIX + Long.toHexString(value);
    }
}
