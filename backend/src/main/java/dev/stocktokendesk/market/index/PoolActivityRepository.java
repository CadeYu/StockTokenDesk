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

    List<PoolCheckpointObservation> findCheckpoints(@Param("chainId") int chainId,
            @Param("poolIds") List<String> poolIds);

    record PoolSwapObservation(String id, String poolId, String protocol, Instant observedAt,
            long blockNumber, String settlementAmountRaw) {
    }

    record PoolCheckpointObservation(String poolId, long lastScannedBlock, Instant updatedAt) {
    }
}
