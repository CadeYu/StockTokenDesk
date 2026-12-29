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
    private static final long UNASSIGNED_ID = 0L;
    private static final int INITIAL_ATTEMPT_COUNT = 0;
    private static final int ATTEMPT_INCREMENT = 1;

    static PoolSyncJob pending(int chainId, PoolProtocol protocol, String poolId, String tokenAddress,
            boolean settlementTokenIsToken0, PoolSyncJobType jobType, Instant windowStart, Instant windowEnd,
            long fromBlock, long toBlock, Instant createdAt) {
        return new PoolSyncJob(UNASSIGNED_ID, chainId, protocol, poolId, tokenAddress, settlementTokenIsToken0,
                jobType, windowStart, windowEnd, fromBlock, toBlock, PoolSyncJobStatus.PENDING,
                INITIAL_ATTEMPT_COUNT, createdAt, null, null, null);
    }

    int nextAttemptCount() {
        return attemptCount + ATTEMPT_INCREMENT;
    }
}
