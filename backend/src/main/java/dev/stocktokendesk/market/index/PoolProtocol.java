package dev.stocktokendesk.market.index;

import dev.stocktokendesk.market.quote.UniswapProtocol;
import java.util.Locale;

public enum PoolProtocol {
    V3,
    V4;

    public static PoolProtocol from(UniswapProtocol protocol) {
        if (protocol == null) {
            throw new IllegalArgumentException("Pool protocol must not be null");
        }
        return switch (protocol) {
            case V3 -> V3;
            case V4 -> V4;
        };
    }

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
