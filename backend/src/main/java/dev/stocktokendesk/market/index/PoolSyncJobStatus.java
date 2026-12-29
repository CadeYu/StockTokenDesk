package dev.stocktokendesk.market.index;

public enum PoolSyncJobStatus {
    PENDING,
    RUNNING,
    RETRY_WAIT,
    SUCCEEDED,
    FAILED;

    static PoolSyncJobStatus afterFailure(int attempt, int maxRetries) {
        if (attempt < PoolIndexerDefaults.MIN_RETRY_COUNT
                || maxRetries < PoolIndexerDefaults.MIN_RETRY_COUNT) {
            throw new IllegalArgumentException("Retry counts must be positive");
        }
        return attempt >= maxRetries ? FAILED : RETRY_WAIT;
    }
}
