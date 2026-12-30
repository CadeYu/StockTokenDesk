package dev.stocktokendesk.market.index;

final class PoolSyncMessages {
    static final String INVALID_MAX_BLOCK_RANGE = "maxBlockRange must be positive";
    static final String INVALID_WORKER_COUNT = "workerCount must be positive";
    static final String INVALID_RETRY_COUNTS = "Retry counts must be positive";
    static final String UNEXPECTED_CHECKPOINT_BLOCK = "unexpected checkpoint block";
    static final String LEASE_LOST = "Pool sync job lease was lost";
    static final String UNKNOWN_FAILURE = "unknown failure";
    static final String MISSING_BLOCK_TIMESTAMP = "missing block timestamp";
    static final String ENQUEUE_FAILED = "Pool activity sync enqueue failed for chain {} and token {}: {}";

    private PoolSyncMessages() {
    }
}
