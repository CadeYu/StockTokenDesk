package dev.stocktokendesk.market.index;

public enum PoolSyncJobStatus {
    PENDING,
    RUNNING,
    RETRY_WAIT,
    SUCCEEDED,
    FAILED
}
