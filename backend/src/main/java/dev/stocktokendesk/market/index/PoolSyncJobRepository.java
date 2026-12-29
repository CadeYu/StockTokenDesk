package dev.stocktokendesk.market.index;

import java.time.Instant;
import java.util.List;
import org.apache.ibatis.annotations.Param;

public interface PoolSyncJobRepository {
    List<PoolSyncJob> findClaimable(@Param("now") Instant now, @Param("limit") int limit);

    int enqueue(PoolSyncJob job);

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
