package dev.stocktokendesk.market;

import dev.stocktokendesk.chain.TokenAddressFormat;

public final class MarketIdentity {
    private MarketIdentity() {
    }

    public static boolean isTokenAddress(String value) {
        return TokenAddressFormat.isAddress(value);
    }

    public static String normalizeTokenAddress(String value) {
        return TokenAddressFormat.normalize(value);
    }
}
