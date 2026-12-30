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
    private static final String RECENT_EXECUTOR = "recentPoolIndexerExecutor";
    private static final String BACKFILL_EXECUTOR = "backfillPoolIndexerExecutor";
    private static final String COORDINATOR_THREAD_PREFIX = "pool-index-enqueue-";
    private static final String RECENT_THREAD_PREFIX = "pool-index-recent-";
    private static final String BACKFILL_THREAD_PREFIX = "pool-index-backfill-";
    private static final int RECENT_WORKER_COUNT = 4;
    private static final int BACKFILL_WORKER_COUNT = 1;

    @Bean
    PoolLogProvider poolLogProvider(MarketRpc rpc) {
        return new RpcPoolLogProvider(rpc);
    }

    @Bean
    BlockTimestampCache blockTimestampCache(MarketRpc rpc) {
        return new BlockTimestampCache(rpc);
    }

    @Bean
    PoolSyncPersistenceService poolSyncPersistenceService(PoolSyncJobRepository repository,
            PoolActivityAggregateRepository aggregates) {
        return new PoolSyncPersistenceService(repository, aggregates);
    }

    @Bean
    PoolSyncCoordinator poolSyncCoordinator(PoolSyncJobRepository jobs, PoolActivityRepository activity,
            MarketRpc rpc, @Qualifier(COORDINATOR_EXECUTOR) Executor executor,
            @Value("${" + PoolIndexerDefaults.MAX_BLOCK_RANGE_PROPERTY + ":" + PoolIndexerDefaults.MAX_BLOCK_RANGE + "}")
            long maxBlockRange,
            @Value("${" + PoolIndexerDefaults.RECENT_MAX_BLOCK_RANGE_PROPERTY + ":"
                    + PoolIndexerDefaults.RECENT_MAX_BLOCK_RANGE + "}") long recentMaxBlockRange) {
        return new PoolSyncCoordinator(jobs, activity, rpc, executor, maxBlockRange, recentMaxBlockRange,
                Clock.systemUTC());
    }

    @Bean
    PoolChainHeadCache poolChainHeadCache(MarketRpc rpc) {
        return new PoolChainHeadCache(rpc);
    }

    @Bean
    PoolIndexerScheduler poolIndexerScheduler(PoolSyncCoordinator coordinator, PoolChainHeadCache chainHead) {
        return new PoolIndexerScheduler(coordinator, chainHead);
    }

    @Bean
    PoolSyncWorker recentPoolSyncWorker(PoolSyncJobRepository jobs, PoolLogProvider logs, MarketRpc rpc,
            PoolSyncPersistenceService persistence, BlockTimestampCache timestamps,
            @Qualifier(RECENT_EXECUTOR) ThreadPoolTaskExecutor executor) {
        return new PoolSyncWorker(jobs, logs, rpc, persistence, executor, executor.getCorePoolSize(),
                Clock.systemUTC(), PoolSyncLane.RECENT, timestamps);
    }

    @Bean
    PoolSyncWorker backfillPoolSyncWorker(PoolSyncJobRepository jobs, PoolLogProvider logs, MarketRpc rpc,
            PoolSyncPersistenceService persistence, BlockTimestampCache timestamps,
            @Qualifier(BACKFILL_EXECUTOR) ThreadPoolTaskExecutor executor) {
        return new PoolSyncWorker(jobs, logs, rpc, persistence, executor, executor.getCorePoolSize(),
                Clock.systemUTC(), PoolSyncLane.BACKFILL, timestamps);
    }

    @Bean(COORDINATOR_EXECUTOR)
    ThreadPoolTaskExecutor poolSyncCoordinatorExecutor() {
        return fixedPool(COORDINATOR_THREAD_PREFIX, 1, 100);
    }

    @Bean(RECENT_EXECUTOR)
    ThreadPoolTaskExecutor recentPoolIndexerExecutor() {
        return fixedPool(RECENT_THREAD_PREFIX, RECENT_WORKER_COUNT, RECENT_WORKER_COUNT * 2);
    }

    @Bean(BACKFILL_EXECUTOR)
    ThreadPoolTaskExecutor backfillPoolIndexerExecutor() {
        return fixedPool(BACKFILL_THREAD_PREFIX, BACKFILL_WORKER_COUNT, BACKFILL_WORKER_COUNT * 2);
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
