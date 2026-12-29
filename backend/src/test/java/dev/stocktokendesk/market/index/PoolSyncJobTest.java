package dev.stocktokendesk.market.index;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.time.Instant;
import org.junit.jupiter.api.Test;

class PoolSyncJobTest {
    @Test
    void jobTypesDeclareCheckpointPersistencePolicy() {
        assertEquals(true, PoolSyncJobType.BACKFILL.persistsCheckpoint());
        assertEquals(false, PoolSyncJobType.RECENT.persistsCheckpoint());
        assertEquals(true, PoolSyncJobType.INCREMENTAL.persistsCheckpoint());
    }

    @Test
    void pendingFactoryOwnsInitialPersistenceState() {
        Instant createdAt = Instant.parse("2026-12-29T00:00:00Z");

        PoolSyncJob job = PoolSyncJob.pending(4663, PoolProtocol.V3, "pool", "token", true,
                PoolSyncJobType.RECENT, createdAt.minusSeconds(3600), createdAt, 10, 20, createdAt);

        assertEquals(0L, job.id());
        assertEquals(PoolSyncJobStatus.PENDING, job.status());
        assertEquals(0, job.attemptCount());
        assertEquals(createdAt, job.nextAttemptAt());
        assertNull(job.leaseOwner());
        assertNull(job.leaseUntil());
        assertNull(job.lastError());
    }
}
