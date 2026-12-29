package dev.stocktokendesk.chain;

public final class TokenAddressFormat {
    private static final String INVALID_TOKEN_ADDRESS = "Invalid token address";

    private TokenAddressFormat() {
    }

    public static boolean isAddress(String value) {
        return EvmAddressFormat.isAddress(value);
    }

    public static String normalize(String value) {
        if (!isAddress(value)) {
            throw new IllegalArgumentException(INVALID_TOKEN_ADDRESS);
        }
        return EvmAddressFormat.normalize(value);
    }
}
