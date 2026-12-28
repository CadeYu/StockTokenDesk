package dev.stocktokendesk.market.index;

import java.util.Locale;

public enum PoolProtocol {
    V3,
    V4;

    public static PoolProtocol parse(String value) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("Pool protocol must not be blank");
        }
        try {
            return valueOf(value.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException invalid) {
            throw new IllegalArgumentException("Unsupported pool protocol: " + value, invalid);
        }
    }
}
