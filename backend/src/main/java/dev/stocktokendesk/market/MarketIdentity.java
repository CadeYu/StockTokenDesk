package dev.stocktokendesk.market;

import java.util.Locale;
import java.util.regex.Pattern;

public final class MarketIdentity {
    private static final Pattern TOKEN_ADDRESS = Pattern.compile("0x[0-9a-fA-F]{40}");

    private MarketIdentity() {
    }

    public static boolean isTokenAddress(String value) {
        return value != null && TOKEN_ADDRESS.matcher(value).matches();
    }

    public static String normalizeTokenAddress(String value) {
        if (!isTokenAddress(value)) {
            throw new IllegalArgumentException("Invalid token address");
        }
        return value.toLowerCase(Locale.ROOT);
    }
}
