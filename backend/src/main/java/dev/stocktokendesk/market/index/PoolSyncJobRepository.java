package dev.stocktokendesk.market.index;

import java.time.Instant;
import java.util.List;
import org.apache.ibatis.annotations.Param;

public interface PoolSyncJobRepository {
    List<PoolSyncJob> findClaimable(@Param("now") Instant now, @Param("limit") int limit,
            @Param("jobTypes") List<PoolSyncJobType> jobTypes);

    int enqueue(PoolSyncJob job);

    default int skipStaleRecent(Instant windowStart, Instant updatedAt) {
        return 0;
    }

    default boolean hasActiveRecent(int chainId, PoolProtocol protocol, String poolId) {
        return false;
    }

    default Long findRecentCheckpoint(int chainId, PoolProtocol protocol, String poolId) {
        return null;
    }

    default int upsertRecentCheckpoint(PoolCheckpoint checkpoint, Instant updatedAt) {
        return 0;
    }

    int claim(@Param("id") long id, @Param("owner") String owner, @Param("now") Instant now,
            @Param("leaseUntil") Instant leaseUntil);

    int insertEvent(PoolSwapEvent event);

    int upsertCheckpoint(@Param("checkpoint") PoolCheckpoint checkpoint, @Param("updatedAt") Instant updatedAt);

    int complete(@Param("id") long id, @Param("owner") String owner, @Param("updatedAt") Instant updatedAt,
            @Param("scannedThroughAt") Instant scannedThroughAt);

    int fail(@Param("id") long id, @Param("owner") String owner, @Param("status") PoolSyncJobStatus status,
            @Param("attemptCount") int attemptCount, @Param("nextAttemptAt") Instant nextAttemptAt,
            @Param("lastError") String lastError, @Param("updatedAt") Instant updatedAt);
}
