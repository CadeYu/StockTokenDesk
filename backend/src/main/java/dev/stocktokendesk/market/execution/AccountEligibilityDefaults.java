package dev.stocktokendesk.market.execution;

import java.time.Duration;

final class AccountEligibilityDefaults {
    static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(3);
    static final Duration REQUEST_TIMEOUT = Duration.ofSeconds(5);
    static final int MAX_RESPONSE_BYTES = 64 * 1024;

    private AccountEligibilityDefaults() {
    }
}
