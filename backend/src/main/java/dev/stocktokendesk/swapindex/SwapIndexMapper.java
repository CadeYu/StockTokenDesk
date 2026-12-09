package dev.stocktokendesk.swapindex;

import dev.stocktokendesk.market.poolindex.IndexedPool;
import org.apache.ibatis.annotations.Param;

public interface SwapIndexMapper {
    record Observation(boolean reorgPending, Long tip, boolean matched) {}

    Observation observe(@Param("pool") IndexedPool pool, @Param("height") long height,
                        @Param("blockHash") String blockHash, @Param("txHash") String transactionHash);
}
