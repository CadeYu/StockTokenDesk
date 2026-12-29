package dev.stocktokendesk.market.index;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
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
    void exposesSuccessfulCompletionAsDomainBehavior() {
        assertTrue(PoolSyncJobStatus.SUCCEEDED.isSuccessful());
        assertFalse(PoolSyncJobStatus.RETRY_WAIT.isSuccessful());
    }

    @Test
    void failureAttemptsResolveToRetryOrTerminalStatus() {
        assertEquals(PoolSyncJobStatus.RETRY_WAIT, PoolSyncJobStatus.afterFailure(1, 5));
        assertEquals(PoolSyncJobStatus.RETRY_WAIT, PoolSyncJobStatus.afterFailure(4, 5));
        assertEquals(PoolSyncJobStatus.FAILED, PoolSyncJobStatus.afterFailure(5, 5));
        assertEquals(PoolSyncJobStatus.FAILED, PoolSyncJobStatus.afterFailure(6, 5));
    }

    @Test
    void failureStatusRejectsInvalidRetryPolicy() {
        org.junit.jupiter.api.Assertions.assertThrows(IllegalArgumentException.class,
                () -> PoolSyncJobStatus.afterFailure(0, 5));
        org.junit.jupiter.api.Assertions.assertThrows(IllegalArgumentException.class,
                () -> PoolSyncJobStatus.afterFailure(1, 0));
    }

    @Test
    void failureDecisionCombinesRetryStateAndSchedule() {
        Instant failedAt = Instant.parse("2026-12-29T12:00:00Z");
        PoolSyncJob job = new PoolSyncJob(1, 4663, PoolProtocol.V3, "pool", "token", true,
                PoolSyncJobType.RECENT, Instant.EPOCH, Instant.EPOCH, 10, 20, PoolSyncJobStatus.RETRY_WAIT,
                4, Instant.EPOCH, "owner", Instant.EPOCH, "failure");

        PoolSyncFailure failure = PoolSyncFailure.from(job, failedAt, 5, java.time.Duration.ofSeconds(30));

        assertEquals(PoolSyncJobStatus.FAILED, failure.status());
        assertEquals(5, failure.attemptCount());
        assertEquals(failedAt.plusSeconds(30), failure.nextAttemptAt());
    }

    @Test
    void nextAttemptCountAdvancesTheJobRetrySequence() {
        PoolSyncJob job = new PoolSyncJob(1, 4663, PoolProtocol.V3, "pool", "token", true,
                PoolSyncJobType.RECENT, Instant.EPOCH, Instant.EPOCH, 10, 20, PoolSyncJobStatus.RETRY_WAIT,
                2, Instant.EPOCH, "owner", Instant.EPOCH, "failure");

        assertEquals(3, job.nextAttemptCount());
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
