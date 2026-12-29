package dev.stocktokendesk.market.range;

import java.time.Duration;

final class RangeAnalysisLimits {
    static final int MAX_BLOCKS = 10_000;
    static final int MAX_ROWS = 20_000;
    static final Duration MAX_TIME_WINDOW = Duration.ofDays(7);

    private RangeAnalysisLimits() {
    }
}
