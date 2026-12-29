package dev.stocktokendesk.market.activity;

import dev.stocktokendesk.chain.BlockNumberFormat;
import java.time.Duration;
import java.time.Instant;

final class PoolActivityDefaults {
    static final String DEFAULT_WINDOW_LABEL = "24h";
    static final String WEEK_WINDOW_LABEL = "7d";
    static final long MIN_WINDOW_SECONDS = 1L;
    static final Duration BUCKET_DURATION = Duration.ofHours(1);
    static final Duration STALE_AFTER = Duration.ofHours(2);
    static final int MIN_BUCKET_SECONDS = 1;
    static final long MAX_BUCKET_COUNT = Integer.MAX_VALUE;
    static final long NO_INDEXED_BLOCK = BlockNumberFormat.MIN_BLOCK_NUMBER;
    static final long NO_COVERAGE_START = Long.MAX_VALUE;
    static final long NO_COVERAGE_END = Long.MIN_VALUE;
    static final Instant NO_OBSERVED_TIME = Instant.EPOCH;
    static final Instant NO_SCANNED_TIME = Instant.MIN;

    private PoolActivityDefaults() {
    }
}
