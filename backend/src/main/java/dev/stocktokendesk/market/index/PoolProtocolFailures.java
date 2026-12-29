package dev.stocktokendesk.market.index;

import java.io.IOException;

final class PoolProtocolFailures {
    private static final String UNSUPPORTED_POOL_PROTOCOL_PREFIX = "Unsupported pool protocol: ";

    private PoolProtocolFailures() {
    }

    static IllegalArgumentException unsupported(String value, Throwable cause) {
        return new IllegalArgumentException(UNSUPPORTED_POOL_PROTOCOL_PREFIX + value, cause);
    }

    static IOException unsupported(PoolProtocol protocol) {
        return new IOException(UNSUPPORTED_POOL_PROTOCOL_PREFIX + protocol);
    }
}
