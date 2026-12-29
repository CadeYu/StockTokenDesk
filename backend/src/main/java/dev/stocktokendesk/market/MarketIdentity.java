package dev.stocktokendesk.market;

import dev.stocktokendesk.chain.EvmAddressFormat;

public final class MarketIdentity {
    private MarketIdentity() {
    }

    public static boolean isTokenAddress(String value) {
        return EvmAddressFormat.isAddress(value);
    }

    public static String normalizeTokenAddress(String value) {
        if (!isTokenAddress(value)) {
            throw new IllegalArgumentException("Invalid token address");
        }
        return EvmAddressFormat.normalize(value);
    }
}
