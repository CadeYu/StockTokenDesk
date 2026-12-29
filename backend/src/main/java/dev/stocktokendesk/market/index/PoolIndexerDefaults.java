package dev.stocktokendesk.market.index;

import java.time.Duration;
import java.time.Instant;

final class PoolIndexerDefaults {
    static final String ENABLED_PROPERTY = "POOL_INDEXER_ENABLED";
    static final String ENABLED_VALUE = "true";
    static final String WORKER_COUNT_PROPERTY = "POOL_INDEXER_WORKER_COUNT";
    static final String POLL_INTERVAL_PROPERTY = "POOL_INDEXER_POLL_INTERVAL_MS";
    static final String MAX_BLOCK_RANGE_PROPERTY = "POOL_INDEXER_MAX_BLOCK_RANGE";

    static final long MIN_BLOCK_RANGE = 1L;
    static final long MAX_BLOCK_RANGE = 2_000L;
    private static final int MIN_WORKER_COUNT = 1;
    static final int NO_AVAILABLE_PERMITS = 0;
    static final int WORKER_COUNT = 2;
    static final long POLL_INTERVAL_MILLIS = 30_000L;
    static final int MIN_RETRY_COUNT = 1;
    static final int MAX_RETRIES = 5;
    static final int COORDINATOR_THREAD_COUNT = 1;
    static final int COORDINATOR_QUEUE_CAPACITY = 100;
    static final int WORKER_QUEUE_MULTIPLIER = 2;
    static final Instant NON_RECENT_WINDOW_ANCHOR = Instant.parse("1970-01-02T00:00:00Z");
    static final Duration LEASE = Duration.ofMinutes(2);
    static final Duration RETRY_DELAY = Duration.ofSeconds(30);

    static int requireWorkerCount(int workerCount) {
        if (workerCount < MIN_WORKER_COUNT) throw new IllegalArgumentException(PoolSyncMessages.INVALID_WORKER_COUNT);
        return workerCount;
    }

    private PoolIndexerDefaults() {
    }
}
