package dev.stocktokendesk.market.index;

import dev.stocktokendesk.market.rpc.MarketRpcFields;
import dev.stocktokendesk.market.rpc.MarketRpcMethods;

import com.fasterxml.jackson.databind.JsonNode;
import dev.stocktokendesk.market.rpc.MarketRpc;
import dev.stocktokendesk.market.rpc.MarketRpcLimits;
import java.io.IOException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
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
@ConditionalOnProperty(name = PoolIndexerDefaults.ENABLED_PROPERTY, havingValue = "true", matchIfMissing = true)
@ConditionalOnBean(MarketRpc.class)
final class PoolSyncWorker {
    private static final int ERROR_MESSAGE_MAX_LENGTH = 500;
    private static final Map<PoolProtocol, PoolSwapLogDecoder> DECODERS = Map.of(
            PoolProtocol.V3, new UniswapV3SwapLogDecoder(),
            PoolProtocol.V4, new UniswapV4SwapLogDecoder());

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
        if (workerCount <= 0) throw new IllegalArgumentException("workerCount must be positive");
        this.workerCount = workerCount;
        this.clock = clock;
        this.permits = new Semaphore(workerCount);
    }

    @Scheduled(fixedDelayString = "${" + PoolIndexerDefaults.POLL_INTERVAL_PROPERTY + ":"
            + PoolIndexerDefaults.POLL_INTERVAL_MILLIS + "}")
    void dispatch() {
        int available = permits.availablePermits();
        if (available == 0) return;

        Instant now = clock.instant();
        for (PoolSyncJob candidate : jobs.findClaimable(now, Math.min(workerCount, available))) {
            if (!permits.tryAcquire()) return;

            Instant leaseUntil = now.plus(PoolIndexerDefaults.LEASE);
            if (jobs.claim(candidate.id(), owner, now, leaseUntil) != 1) {
                permits.release();
                continue;
            }

            try {
                executor.execute(() -> process(candidate));
            } catch (RejectedExecutionException failure) {
                permits.release();
                int attempt = candidate.attemptCount() + 1;
                PoolSyncJobStatus retryStatus = attempt >= PoolIndexerDefaults.MAX_RETRIES
                        ? PoolSyncJobStatus.FAILED
                        : PoolSyncJobStatus.RETRY_WAIT;
                jobs.fail(candidate.id(), owner, retryStatus, attempt, clock.instant().plus(PoolIndexerDefaults.RETRY_DELAY),
                        failure.getClass().getSimpleName() + ": " + safeMessage(failure), clock.instant());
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
            int attempt = job.attemptCount() + 1;
            PoolSyncJobStatus status = attempt >= PoolIndexerDefaults.MAX_RETRIES
                    ? PoolSyncJobStatus.FAILED : PoolSyncJobStatus.RETRY_WAIT;
            jobs.fail(job.id(), owner, status, attempt, clock.instant().plus(PoolIndexerDefaults.RETRY_DELAY),
                    failure.getClass().getSimpleName() + ": " + safeMessage(failure), clock.instant());
        } finally {
            permits.release();
        }
    }

    private PoolSwapEvent decode(RawPoolLog rawLog) throws IOException {
        PoolSwapLogDecoder decoder = DECODERS.get(rawLog.protocol());
        if (decoder == null) {
            throw new IOException("Unsupported pool protocol: " + rawLog.protocol());
        }
        return decoder.decode(rawLog);
    }

    private PoolSwapEvent withTimestamp(PoolSwapEvent event) throws IOException {
        JsonNode block = rpc.call(MarketRpcMethods.ETH_GET_BLOCK_BY_NUMBER,
                MarketRpc.JSON.createArrayNode().add(MarketRpc.quantity(event.blockNumber())).add(false));
        MarketRpc.require(MarketRpc.quantity(block, MarketRpcFields.BLOCK_HEADER_NUMBER, MarketRpcLimits.BLOCK_NUMBER_MAX_BITS) == event.blockNumber(),
                "unexpected block number");
        return new PoolSwapEvent(event.chainId(), event.protocol(), event.poolId(), event.tokenAddress(),
                event.transactionHash(), event.logIndex(), event.blockNumber(), event.blockHash(),
                Instant.ofEpochSecond(MarketRpc.quantity(block, MarketRpcFields.BLOCK_TIMESTAMP, MarketRpcLimits.BLOCK_NUMBER_MAX_BITS)), event.settlementAmountRaw(),
                event.token0AmountRaw(), event.token1AmountRaw());
    }

    private BlockObservation blockObservation(long blockNumber) throws IOException {
        JsonNode block = rpc.call(MarketRpcMethods.ETH_GET_BLOCK_BY_NUMBER,
                MarketRpc.JSON.createArrayNode().add(MarketRpc.quantity(blockNumber)).add(false));
        MarketRpc.require(MarketRpc.quantity(block, MarketRpcFields.BLOCK_HEADER_NUMBER, MarketRpcLimits.BLOCK_NUMBER_MAX_BITS) == blockNumber,
                "unexpected checkpoint block");
        return new BlockObservation(MarketRpc.hash(block, MarketRpcFields.BLOCK_HEADER_HASH),
                Instant.ofEpochSecond(MarketRpc.quantity(block, MarketRpcFields.BLOCK_TIMESTAMP, MarketRpcLimits.BLOCK_NUMBER_MAX_BITS)));
    }

    private record BlockObservation(String hash, Instant timestamp) {
    }

    private static String safeMessage(Throwable failure) {
        String message = failure.getMessage();
        return message == null || message.isBlank() ? "unknown failure"
                : message.substring(0, Math.min(message.length(), ERROR_MESSAGE_MAX_LENGTH));
    }
}
