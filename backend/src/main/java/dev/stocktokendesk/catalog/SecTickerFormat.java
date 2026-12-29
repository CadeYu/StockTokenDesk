package dev.stocktokendesk.catalog;

import java.util.Locale;

final class SecTickerFormat {
    private SecTickerFormat() {
    }

    static String normalize(String value) {
        if (value == null) {
            return null;
        }
        String normalized = value.trim();
        return normalized.isEmpty() ? null : normalized.toUpperCase(Locale.ROOT);
    }
}
