package dev.stocktokendesk.market.index;

public enum PoolSyncJobStatus {
    PENDING,
    RUNNING,
    RETRY_WAIT,
    SUCCEEDED,
    FAILED,
    SKIPPED;

    public boolean isSuccessful() {
        return this == SUCCEEDED;
    }

    static PoolSyncJobStatus afterFailure(int attempt, int maxRetries) {
        if (attempt < PoolIndexerDefaults.MIN_RETRY_COUNT
                || maxRetries < PoolIndexerDefaults.MIN_RETRY_COUNT) {
            throw new IllegalArgumentException(PoolSyncMessages.INVALID_RETRY_COUNTS);
        }
        return attempt >= maxRetries ? FAILED : RETRY_WAIT;
    }
}
