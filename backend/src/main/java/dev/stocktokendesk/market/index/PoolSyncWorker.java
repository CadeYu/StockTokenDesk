package dev.stocktokendesk.market.index;

import com.fasterxml.jackson.databind.JsonNode;
import dev.stocktokendesk.market.rpc.MarketRpc;
import dev.stocktokendesk.market.rpc.MarketRpcFields;
import dev.stocktokendesk.market.rpc.MarketRpcLimits;
import dev.stocktokendesk.market.rpc.MarketRpcMethods;
import dev.stocktokendesk.market.rpc.MarketRpcValidationMessages;
import java.io.IOException;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.Semaphore;
import org.springframework.scheduling.annotation.Scheduled;

final class PoolSyncWorker {
    private static final int ERROR_MESSAGE_MAX_LENGTH = 500;
    private final PoolSyncJobRepository jobs;
    private final PoolLogProvider logs;
    private final MarketRpc rpc;
    private final PoolSyncPersistenceService persistence;
    private final Executor executor;
    private final Clock clock;
    private final Semaphore permits;
    private final PoolSyncLane lane;
    private final BlockTimestampCache timestamps;
    private final String owner = UUID.randomUUID().toString();

    PoolSyncWorker(PoolSyncJobRepository jobs, PoolLogProvider logs, MarketRpc rpc,
            PoolSyncPersistenceService persistence, Executor executor, int workerCount, Clock clock) {
        this(jobs, logs, rpc, persistence, executor, workerCount, clock, PoolSyncLane.BACKFILL,
                new BlockTimestampCache(rpc));
    }

    PoolSyncWorker(PoolSyncJobRepository jobs, PoolLogProvider logs, MarketRpc rpc,
            PoolSyncPersistenceService persistence, Executor executor, int workerCount, Clock clock,
            PoolSyncLane lane) {
        this(jobs, logs, rpc, persistence, executor, workerCount, clock, lane, new BlockTimestampCache(rpc));
    }

    PoolSyncWorker(PoolSyncJobRepository jobs, PoolLogProvider logs, MarketRpc rpc,
            PoolSyncPersistenceService persistence, Executor executor, int workerCount, Clock clock,
            PoolSyncLane lane, BlockTimestampCache timestamps) {
        this.jobs = jobs;
        this.logs = logs;
        this.rpc = rpc;
        this.persistence = persistence;
        this.executor = executor;
        this.clock = clock;
        this.lane = lane;
        this.timestamps = timestamps;
        this.permits = new Semaphore(PoolIndexerDefaults.requireWorkerCount(workerCount));
    }

    @Scheduled(fixedDelayString = "${" + PoolIndexerDefaults.POLL_INTERVAL_PROPERTY + ":"
            + PoolIndexerDefaults.POLL_INTERVAL_MILLIS + "}")
    void dispatch() {
        int available = permits.availablePermits();
        if (available == PoolIndexerDefaults.NO_AVAILABLE_PERMITS) return;

        Instant now = clock.instant();
        for (PoolSyncJob candidate : jobs.findClaimable(now, available, lane.jobTypes())) {
            if (!permits.tryAcquire()) return;

            if (!claim(candidate, now)) continue;
            try {
                executor.execute(() -> process(candidate));
            } catch (RejectedExecutionException failure) {
                permits.release();
                fail(candidate, failure);
            }
        }
    }

    private boolean claim(PoolSyncJob candidate, Instant now) {
        boolean claimed = false;
        try {
            int updated = jobs.claim(candidate.id(), owner, now, now.plus(PoolIndexerDefaults.LEASE));
            claimed = PoolSyncPersistenceRules.isExpectedSingleRowUpdate(updated);
            return claimed;
        } finally {
            // A lost race or database error leaves no task to release this permit.
            if (!claimed) permits.release();
        }
    }

    private void process(PoolSyncJob job) {
        try {
            PoolLogQuery query = new PoolLogQuery(job.chainId(), job.protocol(), job.poolId(), job.tokenAddress(),
                    job.settlementTokenIsToken0(), job.fromBlock(), job.toBlock());
            List<RawPoolLog> rawLogs = logs.logs(query);
            Set<Long> blockNumbers = new LinkedHashSet<>();
            for (RawPoolLog rawLog : rawLogs) {
                blockNumbers.add(rawLog.blockNumber());
            }
            Map<Long, Instant> blockTimestamps = timestamps.resolveAll(new ArrayList<>(blockNumbers));
            List<PoolSwapEvent> events = new ArrayList<>();
            for (RawPoolLog rawLog : rawLogs) {
                PoolSwapEvent decoded = rawLog.protocol().decoder().decode(rawLog);
                events.add(withTimestamp(decoded, blockTimestamps));
            }
            BlockObservation endBlock = blockObservation(job.toBlock());
            PoolCheckpoint checkpoint = new PoolCheckpoint(job.chainId(), job.protocol(), job.poolId(), job.toBlock(),
                    endBlock.hash(), endBlock.timestamp());
            persistence.commit(job, events, checkpoint, clock.instant(), owner);
        } catch (IOException | RuntimeException failure) {
            fail(job, failure);
        } finally {
            permits.release();
        }
    }

    private void fail(PoolSyncJob job, Throwable failure) {
        Instant failedAt = clock.instant();
        PoolSyncFailure retry = PoolSyncFailure.from(job, failedAt, PoolIndexerDefaults.MAX_RETRIES,
                PoolIndexerDefaults.RETRY_DELAY);
        jobs.fail(job.id(), owner, retry.status(), retry.attemptCount(), retry.nextAttemptAt(),
                failure.getClass().getSimpleName() + ": " + safeMessage(failure), failedAt);
    }

    private PoolSwapEvent withTimestamp(PoolSwapEvent event, Map<Long, Instant> blockTimestamps) throws IOException {
        Instant observedAt = blockTimestamps.get(event.blockNumber());
        if (observedAt == null) {
            throw new IOException(PoolSyncMessages.MISSING_BLOCK_TIMESTAMP);
        }
        return new PoolSwapEvent(event.chainId(), event.protocol(), event.poolId(), event.tokenAddress(),
                event.transactionHash(), event.logIndex(), event.blockNumber(), event.blockHash(), observedAt,
                event.settlementAmountRaw(), event.token0AmountRaw(), event.token1AmountRaw());
    }

    private BlockObservation blockObservation(long blockNumber) throws IOException {
        JsonNode block = rpc.call(MarketRpcMethods.ETH_GET_BLOCK_BY_NUMBER,
                MarketRpc.blockByNumberParams(MarketRpc.quantity(blockNumber)));
        MarketRpc.require(MarketRpc.quantity(block, MarketRpcFields.BLOCK_HEADER_NUMBER, MarketRpcLimits.BLOCK_NUMBER_MAX_BITS) == blockNumber,
                PoolSyncMessages.UNEXPECTED_CHECKPOINT_BLOCK);
        Instant timestamp = Instant.ofEpochSecond(MarketRpc.quantity(block, MarketRpcFields.BLOCK_TIMESTAMP,
                MarketRpcLimits.BLOCK_NUMBER_MAX_BITS));
        timestamps.remember(blockNumber, timestamp);
        return new BlockObservation(MarketRpc.hash(block, MarketRpcFields.BLOCK_HEADER_HASH), timestamp);
    }

    private record BlockObservation(String hash, Instant timestamp) {
    }

    private static String safeMessage(Throwable failure) {
        String message = failure.getMessage();
        return message == null || message.isBlank() ? PoolSyncMessages.UNKNOWN_FAILURE
                : message.substring(0, Math.min(message.length(), ERROR_MESSAGE_MAX_LENGTH));
    }
}
