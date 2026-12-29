package dev.stocktokendesk.market.index;

import dev.stocktokendesk.market.rpc.MarketRpc;
import java.time.Clock;
import java.util.concurrent.Executor;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

@Configuration(proxyBeanMethods = false)
@EnableScheduling
@ConditionalOnProperty(name = PoolIndexerDefaults.ENABLED_PROPERTY,
        havingValue = PoolIndexerDefaults.ENABLED_VALUE, matchIfMissing = true)
@ConditionalOnBean(MarketRpc.class)
class PoolIndexerConfiguration {
    private static final String COORDINATOR_EXECUTOR = "poolSyncCoordinatorExecutor";
    private static final String WORKER_EXECUTOR = "poolIndexerExecutor";
    private static final String COORDINATOR_THREAD_PREFIX = "pool-index-enqueue-";
    private static final String WORKER_THREAD_PREFIX = "pool-indexer-";

    @Bean
    PoolLogProvider poolLogProvider(MarketRpc rpc) {
        return new RpcPoolLogProvider(rpc);
    }

    @Bean
    PoolSyncPersistenceService poolSyncPersistenceService(PoolSyncJobRepository repository) {
        return new PoolSyncPersistenceService(repository);
    }

    @Bean
    PoolSyncCoordinator poolSyncCoordinator(PoolSyncJobRepository jobs, PoolActivityRepository activity,
            MarketRpc rpc, @Qualifier(COORDINATOR_EXECUTOR) Executor executor,
            @Value("${" + PoolIndexerDefaults.MAX_BLOCK_RANGE_PROPERTY + ":" + PoolIndexerDefaults.MAX_BLOCK_RANGE + "}")
            long maxBlockRange) {
        return new PoolSyncCoordinator(jobs, activity, rpc, executor, maxBlockRange);
    }

    @Bean
    PoolSyncWorker poolSyncWorker(PoolSyncJobRepository jobs, PoolLogProvider logs, MarketRpc rpc,
            PoolSyncPersistenceService persistence, @Qualifier(WORKER_EXECUTOR) ThreadPoolTaskExecutor executor) {
        return new PoolSyncWorker(jobs, logs, rpc, persistence, executor, executor.getCorePoolSize(), Clock.systemUTC());
    }

    @Bean(COORDINATOR_EXECUTOR)
    ThreadPoolTaskExecutor poolSyncCoordinatorExecutor() {
        return fixedPool(COORDINATOR_THREAD_PREFIX, PoolIndexerDefaults.COORDINATOR_THREAD_COUNT,
                PoolIndexerDefaults.COORDINATOR_QUEUE_CAPACITY);
    }

    @Bean(WORKER_EXECUTOR)
    ThreadPoolTaskExecutor poolIndexerExecutor(@Value("${" + PoolIndexerDefaults.WORKER_COUNT_PROPERTY + ":"
            + PoolIndexerDefaults.WORKER_COUNT + "}") int workerCount) {
        return fixedPool(WORKER_THREAD_PREFIX, PoolIndexerDefaults.requireWorkerCount(workerCount),
                Math.multiplyExact(workerCount, PoolIndexerDefaults.WORKER_QUEUE_MULTIPLIER));
    }

    private static ThreadPoolTaskExecutor fixedPool(String prefix, int threads, int capacity) {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(threads);
        executor.setMaxPoolSize(threads);
        executor.setQueueCapacity(capacity);
        executor.setThreadNamePrefix(prefix);
        return executor;
    }
}
