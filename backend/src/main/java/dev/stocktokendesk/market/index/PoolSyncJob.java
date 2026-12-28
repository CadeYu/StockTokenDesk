package dev.stocktokendesk.market.index;

import java.time.Instant;

public record PoolSyncJob(
        long id,
        int chainId,
        PoolProtocol protocol,
        String poolId,
        String tokenAddress,
        boolean settlementTokenIsToken0,
        PoolSyncJobType jobType,
        Instant windowStart,
        Instant windowEnd,
        long fromBlock,
        long toBlock,
        PoolSyncJobStatus status,
        int attemptCount,
        Instant nextAttemptAt,
        String leaseOwner,
        Instant leaseUntil,
        String lastError) {
}
