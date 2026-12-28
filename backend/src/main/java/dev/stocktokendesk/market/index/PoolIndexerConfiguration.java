package dev.stocktokendesk.market.index;

import dev.stocktokendesk.market.rpc.MarketRpc;
import java.util.concurrent.Executor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

@Configuration(proxyBeanMethods = false)
@EnableScheduling
@ConditionalOnProperty(name = "POOL_INDEXER_ENABLED", havingValue = "true", matchIfMissing = true)
@ConditionalOnBean(MarketRpc.class)
class PoolIndexerConfiguration {
    private static final long DEFAULT_MAX_BLOCK_RANGE = 2000L;
    private static final int COORDINATOR_THREAD_COUNT = 1;
    private static final int COORDINATOR_QUEUE_CAPACITY = 100;
    private static final int DEFAULT_WORKER_COUNT = 2;
    private static final int WORKER_QUEUE_MULTIPLIER = 2;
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
            MarketRpc rpc, @Qualifier("poolSyncCoordinatorExecutor") Executor executor,
            @Value("${POOL_INDEXER_MAX_BLOCK_RANGE:" + DEFAULT_MAX_BLOCK_RANGE + "}") long maxBlockRange) {
        return new PoolSyncCoordinator(jobs, activity, rpc, executor, maxBlockRange);
    }

    @Bean(destroyMethod = "shutdown")
    Executor poolSyncCoordinatorExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(COORDINATOR_THREAD_COUNT);
        executor.setMaxPoolSize(COORDINATOR_THREAD_COUNT);
        executor.setQueueCapacity(COORDINATOR_QUEUE_CAPACITY);
        executor.setThreadNamePrefix("pool-index-enqueue-");
        executor.initialize();
        return executor;
    }

    @Bean(destroyMethod = "shutdown")
    Executor poolIndexerExecutor(@Value("${POOL_INDEXER_WORKER_COUNT:" + DEFAULT_WORKER_COUNT + "}") int workerCount) {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(workerCount);
        executor.setMaxPoolSize(workerCount);
        executor.setQueueCapacity(workerCount * WORKER_QUEUE_MULTIPLIER);
        executor.setThreadNamePrefix("pool-indexer-");
        executor.initialize();
        return executor;
    }
}
