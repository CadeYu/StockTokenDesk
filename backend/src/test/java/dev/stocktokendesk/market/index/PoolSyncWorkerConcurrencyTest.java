package dev.stocktokendesk.market.index;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mysql.cj.jdbc.MysqlDataSource;
import dev.stocktokendesk.market.rpc.MarketRpc;
import dev.stocktokendesk.storage.MapperSessions;
import java.net.URI;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.mybatis.spring.SqlSessionTemplate;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.core.env.MapPropertySource;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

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

    @Test
    void failedClaimDoesNotLeakCapacityOrFailAnUnownedJob() {
        FakeJobs jobs = new FakeJobs(List.of(job(1)));
        List<Runnable> submitted = new ArrayList<>();
        PoolSyncWorker worker = new PoolSyncWorker(jobs, null, null, null, submitted::add, 1, Clock.systemUTC());
        jobs.claimFailure = new IllegalStateException("database unavailable");
        assertThrows(IllegalStateException.class, worker::dispatch);
        assertEquals(0, jobs.failed);
        assertEquals(0, submitted.size());

        jobs.claimFailure = null;
        worker.dispatch();
        worker.dispatch();
        assertEquals(1, submitted.size());
        assertEquals(1, jobs.claimed);
    }

    @Test
    void rejectedSubmissionReleasesCapacityAndRecordsOnlyTheClaimedFailure() {
        FakeJobs jobs = new FakeJobs(List.of(job(1)));
        List<Runnable> submitted = new ArrayList<>();
        Executor executor = task -> {
            if (jobs.claimed == 1) throw new RejectedExecutionException("queue full");
            submitted.add(task);
        };
        PoolSyncWorker worker = new PoolSyncWorker(jobs, null, null, null, executor, 1, Clock.systemUTC());
        worker.dispatch();
        worker.dispatch();
        worker.dispatch();
        assertEquals(1, jobs.failed);
        assertEquals(2, jobs.claimed);
        assertEquals(1, submitted.size());
    }

    @Test
    void losingAClaimLeavesThePermitAvailableForTheNextCandidate() {
        FakeJobs jobs = new FakeJobs(List.of(job(1), job(2)));
        jobs.loseNextClaim = true;
        List<Runnable> submitted = new ArrayList<>();
        PoolSyncWorker worker = new PoolSyncWorker(jobs, null, null, null, submitted::add, 1, Clock.systemUTC());
        worker.dispatch();
        worker.dispatch();
        assertEquals(1, submitted.size());
        assertEquals(1, jobs.claimed);
        assertEquals(0, jobs.failed);
    }

    @Test
    void disabledIndexerDoesNotStartWorkerOrExecutors() {
        try (AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext()) {
            context.getEnvironment().getPropertySources().addFirst(new MapPropertySource("index-test",
                    Map.of("POOL_INDEXER_ENABLED", "false")));
            context.registerBean(MarketRpc.class, () -> new MarketRpc(URI.create("http://127.0.0.1:1")));
            context.register(PoolIndexerConfiguration.class);
            context.refresh();
            assertTrue(context.getBeansOfType(PoolSyncWorker.class).isEmpty());
            assertTrue(context.getBeansOfType(ThreadPoolTaskExecutor.class).isEmpty());
        }
    }

    @Test
    void scheduledWorkerUsesConfiguredExecutorCapacityAndClosesWithContext() throws InterruptedException {
        FakeJobs jobs = new FakeJobs(List.of());
        ThreadPoolTaskExecutor executor;
        try (AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext()) {
            context.getEnvironment().getPropertySources().addFirst(new MapPropertySource("index-test",
                    Map.of("POOL_INDEXER_ENABLED", "true", "POOL_INDEXER_WORKER_COUNT", "3")));
            context.registerBean(MarketRpc.class, () -> new MarketRpc(URI.create("http://127.0.0.1:1")));
            context.registerBean(PoolSyncJobRepository.class, () -> jobs);
            context.registerBean(PoolActivityRepository.class, () ->
                    new SqlSessionTemplate(MapperSessions.factory(new MysqlDataSource())).getMapper(PoolActivityRepository.class));
            context.registerBean(PoolActivityAggregateRepository.class, () ->
                    new SqlSessionTemplate(MapperSessions.factory(new MysqlDataSource())).getMapper(PoolActivityAggregateRepository.class));
            context.register(PoolIndexerConfiguration.class);
            context.refresh();
            assertTrue(jobs.polled.await(5, TimeUnit.SECONDS));
            executor = context.getBean("recentPoolIndexerExecutor", ThreadPoolTaskExecutor.class);
            assertEquals(4, jobs.requestedLimit);
            assertEquals(4, executor.getMaxPoolSize());
            assertEquals(8, executor.getQueueCapacity());
            assertEquals(2, context.getBeansOfType(PoolSyncWorker.class).size());
        }
        assertTrue(executor.getThreadPoolExecutor().isShutdown());
    }

    private static PoolSyncJob job(long id) {
        Instant anchor = Instant.parse("1970-01-02T00:00:00Z");
        return new PoolSyncJob(id, 4663, PoolProtocol.V3, "0xpool", "0xtoken", true,
                PoolSyncJobType.INCREMENTAL, anchor, anchor, 1, 2, PoolSyncJobStatus.PENDING, 0,
                anchor, null, null, null);
    }

    private static final class FakeJobs implements PoolSyncJobRepository {
        private final List<PoolSyncJob> candidates;
        private final CountDownLatch polled = new CountDownLatch(1);
        private int requestedLimit;
        private int claimed;
        private int failed;
        private RuntimeException claimFailure;
        private boolean loseNextClaim;

        private FakeJobs(List<PoolSyncJob> candidates) {
            this.candidates = candidates;
        }

        @Override
        public List<PoolSyncJob> findClaimable(Instant now, int limit, List<PoolSyncJobType> jobTypes) {
            requestedLimit = limit;
            polled.countDown();
            return candidates;
        }

        @Override
        public int enqueue(PoolSyncJob job) {
            return 1;
        }

        @Override
        public int claim(long id, String owner, Instant now, Instant leaseUntil) {
            if (claimFailure != null) throw claimFailure;
            if (loseNextClaim) {
                loseNextClaim = false;
                return 0;
            }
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
            failed++;
            return 1;
        }
    }
}
