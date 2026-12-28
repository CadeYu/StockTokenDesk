package dev.stocktokendesk.catalog;

import java.util.Locale;

public enum SecurityType {
    EQUITY,
    ETF,
    OTHER;

    public static SecurityType parse(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return valueOf(value.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException invalid) {
            return null;
        }
    }

    public static boolean isSupported(String value) {
        return parse(value) != null;
    }
}
