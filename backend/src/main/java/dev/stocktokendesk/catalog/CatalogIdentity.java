package dev.stocktokendesk.catalog;

import java.util.Locale;
import java.util.regex.Pattern;

final class CatalogIdentity {
    private static final Pattern TOKEN_ADDRESS = Pattern.compile("0x[0-9a-fA-F]{40}");

    private CatalogIdentity() {
    }

    static boolean isTokenAddress(String value) {
        return value != null && TOKEN_ADDRESS.matcher(value).matches();
    }

    static String normalizeAddress(String value) {
        if (!isTokenAddress(value)) {
            throw new IllegalArgumentException("Invalid token address");
        }
        return value.toLowerCase(Locale.ROOT);
    }
}
