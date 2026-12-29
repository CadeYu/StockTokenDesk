package dev.stocktokendesk.market.index;

import dev.stocktokendesk.market.rpc.MarketRpcFields;
import dev.stocktokendesk.market.rpc.MarketRpcMethods;

import com.fasterxml.jackson.databind.JsonNode;
import dev.stocktokendesk.market.rpc.MarketRpc;
import dev.stocktokendesk.market.rpc.MarketRpcValidationMessages;
import dev.stocktokendesk.market.rpc.MarketRpcLimits;
import java.io.IOException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.Semaphore;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;

@Component
@ConditionalOnProperty(name = PoolIndexerDefaults.ENABLED_PROPERTY,
        havingValue = PoolIndexerDefaults.ENABLED_VALUE, matchIfMissing = true)
@ConditionalOnBean(MarketRpc.class)
final class PoolSyncWorker {
    private static final int ERROR_MESSAGE_MAX_LENGTH = 500;
    private final PoolSyncJobRepository jobs;
    private final PoolLogProvider logs;
    private final MarketRpc rpc;
    private final PoolSyncPersistenceService persistence;
    private final Executor executor;
    private final int workerCount;
    private final Clock clock;
    private final Semaphore permits;
    private final String owner = UUID.randomUUID().toString();

    @Autowired
    PoolSyncWorker(PoolSyncJobRepository jobs, PoolLogProvider logs, MarketRpc rpc,
            PoolSyncPersistenceService persistence, @Qualifier("poolIndexerExecutor") Executor executor,
            @Value("${" + PoolIndexerDefaults.WORKER_COUNT_PROPERTY + ":" + PoolIndexerDefaults.WORKER_COUNT + "}")
            int workerCount) {
        this(jobs, logs, rpc, persistence, executor, workerCount, Clock.systemUTC());
    }

    PoolSyncWorker(PoolSyncJobRepository jobs, PoolLogProvider logs, MarketRpc rpc,
            PoolSyncPersistenceService persistence, Executor executor, int workerCount, Clock clock) {
        this.jobs = jobs;
        this.logs = logs;
        this.rpc = rpc;
        this.persistence = persistence;
        this.executor = executor;
        if (workerCount < PoolIndexerDefaults.MIN_WORKER_COUNT) {
            throw new IllegalArgumentException(PoolSyncMessages.INVALID_WORKER_COUNT);
        }
        this.workerCount = workerCount;
        this.clock = clock;
        this.permits = new Semaphore(workerCount);
    }

    @Scheduled(fixedDelayString = "${" + PoolIndexerDefaults.POLL_INTERVAL_PROPERTY + ":"
            + PoolIndexerDefaults.POLL_INTERVAL_MILLIS + "}")
    void dispatch() {
        int available = permits.availablePermits();
        if (available == PoolIndexerDefaults.NO_AVAILABLE_PERMITS) return;

        Instant now = clock.instant();
        for (PoolSyncJob candidate : jobs.findClaimable(now, Math.min(workerCount, available))) {
            if (!permits.tryAcquire()) return;

            Instant leaseUntil = now.plus(PoolIndexerDefaults.LEASE);
            if (!PoolSyncPersistenceRules.isExpectedSingleRowUpdate(jobs.claim(candidate.id(), owner, now, leaseUntil))) {
                permits.release();
                continue;
            }

            try {
                executor.execute(() -> process(candidate));
            } catch (RejectedExecutionException failure) {
                permits.release();
                fail(candidate, failure);
            }
        }
    }

    private void process(PoolSyncJob job) {
        try {
            PoolLogQuery query = new PoolLogQuery(job.chainId(), job.protocol(), job.poolId(), job.tokenAddress(),
                    job.settlementTokenIsToken0(), job.fromBlock(), job.toBlock());
            List<RawPoolLog> rawLogs = logs.logs(query);
            List<PoolSwapEvent> events = new ArrayList<>();
            for (RawPoolLog rawLog : rawLogs) {
                PoolSwapEvent decoded = decode(rawLog);
                events.add(withTimestamp(decoded));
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


    private PoolSwapEvent decode(RawPoolLog rawLog) throws IOException {
        return PoolLogRegistry.decoder(rawLog.protocol()).decode(rawLog);
    }

    private PoolSwapEvent withTimestamp(PoolSwapEvent event) throws IOException {
        JsonNode block = rpc.call(MarketRpcMethods.ETH_GET_BLOCK_BY_NUMBER,
                MarketRpc.blockByNumberParams(MarketRpc.quantity(event.blockNumber())));
        MarketRpc.require(MarketRpc.quantity(block, MarketRpcFields.BLOCK_HEADER_NUMBER, MarketRpcLimits.BLOCK_NUMBER_MAX_BITS) == event.blockNumber(),
                MarketRpcValidationMessages.UNEXPECTED_BLOCK_NUMBER);
        return new PoolSwapEvent(event.chainId(), event.protocol(), event.poolId(), event.tokenAddress(),
                event.transactionHash(), event.logIndex(), event.blockNumber(), event.blockHash(),
                Instant.ofEpochSecond(MarketRpc.quantity(block, MarketRpcFields.BLOCK_TIMESTAMP, MarketRpcLimits.BLOCK_NUMBER_MAX_BITS)), event.settlementAmountRaw(),
                event.token0AmountRaw(), event.token1AmountRaw());
    }

    private BlockObservation blockObservation(long blockNumber) throws IOException {
        JsonNode block = rpc.call(MarketRpcMethods.ETH_GET_BLOCK_BY_NUMBER,
                MarketRpc.blockByNumberParams(MarketRpc.quantity(blockNumber)));
        MarketRpc.require(MarketRpc.quantity(block, MarketRpcFields.BLOCK_HEADER_NUMBER, MarketRpcLimits.BLOCK_NUMBER_MAX_BITS) == blockNumber,
                PoolSyncMessages.UNEXPECTED_CHECKPOINT_BLOCK);
        return new BlockObservation(MarketRpc.hash(block, MarketRpcFields.BLOCK_HEADER_HASH),
                Instant.ofEpochSecond(MarketRpc.quantity(block, MarketRpcFields.BLOCK_TIMESTAMP, MarketRpcLimits.BLOCK_NUMBER_MAX_BITS)));
    }

    private record BlockObservation(String hash, Instant timestamp) {
    }

    private static String safeMessage(Throwable failure) {
        String message = failure.getMessage();
        return message == null || message.isBlank() ? PoolSyncMessages.UNKNOWN_FAILURE
                : message.substring(0, Math.min(message.length(), ERROR_MESSAGE_MAX_LENGTH));
    }
}
