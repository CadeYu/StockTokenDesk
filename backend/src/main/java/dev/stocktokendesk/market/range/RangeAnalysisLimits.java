package dev.stocktokendesk.market.range;

import java.time.Duration;

final class RangeAnalysisLimits {
    static final int MAX_BLOCKS = 10_000;
    static final long NO_RESOLVED_BLOCKS = 0L;
    static final int ZERO_SWAP_COUNT = 0;
    static final int MAX_ROWS = 20_000;
    static final int MAX_ROWS_PROBE = MAX_ROWS + 1;
    static final int MAX_PRICE_DIGITS = 78;
    static final Duration MAX_TIME_WINDOW = Duration.ofDays(7);

    private RangeAnalysisLimits() {
    }
}
