package dev.stocktokendesk.market.index;

import dev.stocktokendesk.market.quote.UniswapProtocol;
import java.util.Locale;

public enum PoolProtocol {
    V3(new PoolLogFormat(UniswapV3SwapLogDecoder.SWAP_TOPIC, UniswapV3SwapLogDecoder.DATA_WORDS, null),
            new UniswapV3SwapLogDecoder()),
    V4(new PoolLogFormat(UniswapV4SwapLogDecoder.SWAP_TOPIC, UniswapV4SwapLogDecoder.DATA_WORDS,
            UniswapProtocol.V4.poolManagerAddress()),
            new UniswapV4SwapLogDecoder());

    private final PoolLogFormat logFormat;
    private final PoolSwapLogDecoder decoder;

    PoolProtocol(PoolLogFormat logFormat, PoolSwapLogDecoder decoder) {
        this.logFormat = logFormat;
        this.decoder = decoder;
    }

    PoolLogFormat logFormat() {
        return logFormat;
    }

    PoolSwapLogDecoder decoder() {
        return decoder;
    }

    public static PoolProtocol from(UniswapProtocol protocol) {
        if (protocol == null) {
            throw new IllegalArgumentException(PoolLogValidationMessages.PROTOCOL_REQUIRED);
        }
        return switch (protocol) {
            case V3 -> V3;
            case V4 -> V4;
        };
    }

    public static PoolProtocol parse(String value) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(PoolLogValidationMessages.PROTOCOL_VALUE_REQUIRED);
        }
        try {
            return valueOf(value.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException invalid) {
            throw new IllegalArgumentException(PoolLogValidationMessages.UNSUPPORTED_PROTOCOL_PREFIX + value, invalid);
        }
    }
}
