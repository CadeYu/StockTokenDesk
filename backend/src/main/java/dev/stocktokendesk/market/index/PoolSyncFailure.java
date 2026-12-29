package dev.stocktokendesk.market.index;

import java.time.Duration;
import java.time.Instant;

record PoolSyncFailure(PoolSyncJobStatus status, int attemptCount, Instant nextAttemptAt) {
    static PoolSyncFailure from(PoolSyncJob job, Instant failedAt, int maxRetries, Duration retryDelay) {
        int attemptCount = job.nextAttemptCount();
        PoolSyncJobStatus status = PoolSyncJobStatus.afterFailure(attemptCount, maxRetries);
        return new PoolSyncFailure(status, attemptCount, failedAt.plus(retryDelay));
    }
}
