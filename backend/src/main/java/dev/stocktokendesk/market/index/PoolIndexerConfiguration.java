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
@ConditionalOnProperty(name = PoolIndexerDefaults.ENABLED_PROPERTY,
        havingValue = PoolIndexerDefaults.ENABLED_VALUE, matchIfMissing = true)
@ConditionalOnBean(MarketRpc.class)
class PoolIndexerConfiguration {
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
            @Value("${" + PoolIndexerDefaults.MAX_BLOCK_RANGE_PROPERTY + ":" + PoolIndexerDefaults.MAX_BLOCK_RANGE + "}")
            long maxBlockRange) {
        return new PoolSyncCoordinator(jobs, activity, rpc, executor, maxBlockRange);
    }

    @Bean(destroyMethod = "shutdown")
    Executor poolSyncCoordinatorExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(PoolIndexerDefaults.COORDINATOR_THREAD_COUNT);
        executor.setMaxPoolSize(PoolIndexerDefaults.COORDINATOR_THREAD_COUNT);
        executor.setQueueCapacity(PoolIndexerDefaults.COORDINATOR_QUEUE_CAPACITY);
        executor.setThreadNamePrefix("pool-index-enqueue-");
        executor.initialize();
        return executor;
    }

    @Bean(destroyMethod = "shutdown")
    Executor poolIndexerExecutor(@Value("${" + PoolIndexerDefaults.WORKER_COUNT_PROPERTY + ":"
            + PoolIndexerDefaults.WORKER_COUNT + "}") int workerCount) {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(workerCount);
        executor.setMaxPoolSize(workerCount);
        executor.setQueueCapacity(workerCount * PoolIndexerDefaults.WORKER_QUEUE_MULTIPLIER);
        executor.setThreadNamePrefix("pool-indexer-");
        executor.initialize();
        return executor;
    }
}
