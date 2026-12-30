package dev.stocktokendesk.market.index;

import java.time.Instant;
import java.util.List;
import org.apache.ibatis.annotations.Param;

public interface PoolActivityRepository {
    List<PoolSwapObservation> findSwaps(@Param("chainId") int chainId,
            @Param("tokenAddress") String tokenAddress,
            @Param("poolIds") List<String> poolIds,
            @Param("startTime") Instant startTime,
            @Param("endTime") Instant endTime);

    List<PoolHourObservation> findHours(@Param("chainId") int chainId,
            @Param("tokenAddress") String tokenAddress,
            @Param("poolIds") List<String> poolIds,
            @Param("startTime") Instant startTime,
            @Param("endTime") Instant endTime);

    List<PoolCheckpointObservation> findCheckpoints(@Param("chainId") int chainId,
            @Param("poolIds") List<String> poolIds);

    List<RecentCoverageObservation> findRecentCoverage(@Param("chainId") int chainId,
            @Param("poolIds") List<String> poolIds,
            @Param("windowStart") Instant windowStart,
            @Param("windowEnd") Instant windowEnd);

    record PoolSwapObservation(String id, String poolId, String protocol, Instant observedAt,
            long blockNumber, String settlementAmountRaw) {
    }

    record PoolHourObservation(String id, String poolId, String protocol, Instant hourStart,
            String volumeRaw, int swapCount, Instant lastObservedAt) {
    }

    record PoolCheckpointObservation(String poolId, long lastScannedBlock, Instant lastScannedAt,
            Instant updatedAt) {
    }

    record RecentCoverageObservation(String poolId, Instant windowStart, Instant windowEnd,
            long fromBlock, long toBlock, PoolSyncJobStatus status, Instant completedAt, Instant scannedThroughAt) {
    }
}
