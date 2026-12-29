package dev.stocktokendesk.market.index;

public enum PoolSyncJobStatus {
    PENDING,
    RUNNING,
    RETRY_WAIT,
    SUCCEEDED,
    FAILED;

    static PoolSyncJobStatus afterFailure(int attempt, int maxRetries) {
        if (attempt <= 0 || maxRetries <= 0) {
            throw new IllegalArgumentException("Retry counts must be positive");
        }
        return attempt >= maxRetries ? FAILED : RETRY_WAIT;
    }
}
