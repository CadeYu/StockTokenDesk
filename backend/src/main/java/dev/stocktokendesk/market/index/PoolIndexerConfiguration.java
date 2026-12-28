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
            @Value("${POOL_INDEXER_MAX_BLOCK_RANGE:2000}") long maxBlockRange) {
        return new PoolSyncCoordinator(jobs, activity, rpc, executor, maxBlockRange);
    }

    @Bean(destroyMethod = "shutdown")
    Executor poolSyncCoordinatorExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(1);
        executor.setMaxPoolSize(1);
        executor.setQueueCapacity(100);
        executor.setThreadNamePrefix("pool-index-enqueue-");
        executor.initialize();
        return executor;
    }

    @Bean(destroyMethod = "shutdown")
    Executor poolIndexerExecutor(@Value("${POOL_INDEXER_WORKER_COUNT:2}") int workerCount) {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(workerCount);
        executor.setMaxPoolSize(workerCount);
        executor.setQueueCapacity(workerCount * 2);
        executor.setThreadNamePrefix("pool-indexer-");
        executor.initialize();
        return executor;
    }
}
