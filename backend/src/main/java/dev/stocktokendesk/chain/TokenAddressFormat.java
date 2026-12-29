package dev.stocktokendesk.chain;

public final class TokenAddressFormat {

    private TokenAddressFormat() {
    }

    public static boolean isAddress(String value) {
        return EvmAddressFormat.isAddress(value);
    }

    public static String normalize(String value) {
        if (!isAddress(value)) {
            throw new IllegalArgumentException(ChainFormatMessages.INVALID_TOKEN_ADDRESS);
        }
        return EvmAddressFormat.normalize(value);
    }
}
