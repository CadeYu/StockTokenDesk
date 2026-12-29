package dev.stocktokendesk.market.rpc;

import java.time.Duration;

final class MarketRpcDefaults {
    static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(4);
    static final Duration REQUEST_TIMEOUT = Duration.ofSeconds(10);
    static final int MAX_RESPONSE_BYTES = 16 * 1024 * 1024;
    static final boolean TRANSACTION_HASHES_ONLY = false;

    private MarketRpcDefaults() {
    }
}
