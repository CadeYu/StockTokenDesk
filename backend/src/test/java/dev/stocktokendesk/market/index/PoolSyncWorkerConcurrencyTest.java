package dev.stocktokendesk.market.index;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executor;
import org.junit.jupiter.api.Test;

class PoolSyncWorkerConcurrencyTest {
    @Test
    void claimsAtMostTheConfiguredWorkerCountBeforeTasksFinish() {
        FakeJobs jobs = new FakeJobs(List.of(job(1), job(2)));
        List<Runnable> submitted = new ArrayList<>();
        Executor executor = submitted::add;
        PoolSyncWorker worker = new PoolSyncWorker(jobs, null, null, null, executor, 1,
                Clock.fixed(Instant.parse("2026-12-28T12:00:00Z"), ZoneOffset.UTC));

        worker.dispatch();
        worker.dispatch();

        assertEquals(1, jobs.requestedLimit);
        assertEquals(1, jobs.claimed);
        assertEquals(1, submitted.size());
    }

    private static PoolSyncJob job(long id) {
        Instant anchor = Instant.parse("1970-01-02T00:00:00Z");
        return new PoolSyncJob(id, 4663, PoolProtocol.V3, "0xpool", "0xtoken", true,
                PoolSyncJobType.INCREMENTAL, anchor, anchor, 1, 2, PoolSyncJobStatus.PENDING, 0,
                anchor, null, null, null);
    }

    private static final class FakeJobs implements PoolSyncJobRepository {
        private final List<PoolSyncJob> candidates;
        private int requestedLimit;
        private int claimed;

        private FakeJobs(List<PoolSyncJob> candidates) {
            this.candidates = candidates;
        }

        @Override
        public List<PoolSyncJob> findClaimable(Instant now, int limit) {
            requestedLimit = limit;
            return candidates;
        }

        @Override
        public int enqueue(PoolSyncJob job) {
            return 1;
        }

        @Override
        public int claim(long id, String owner, Instant now, Instant leaseUntil) {
            claimed++;
            return 1;
        }

        @Override
        public int insertEvent(PoolSwapEvent event) {
            return 1;
        }

        @Override
        public int upsertCheckpoint(PoolCheckpoint checkpoint, Instant updatedAt) {
            return 1;
        }

        @Override
        public int complete(long id, String owner, Instant updatedAt, Instant scannedThroughAt) {
            return 1;
        }

        @Override
        public int fail(long id, String owner, PoolSyncJobStatus status, int attemptCount,
                Instant nextAttemptAt, String lastError, Instant updatedAt) {
            return 1;
        }
    }
}
