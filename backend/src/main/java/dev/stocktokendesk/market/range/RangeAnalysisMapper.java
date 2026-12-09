package dev.stocktokendesk.market.range;

import dev.stocktokendesk.market.poolindex.IndexedPool;
import java.util.List;
import org.apache.ibatis.annotations.Param;

public interface RangeAnalysisMapper {
    record Row(boolean pending, Long height, String transactionHash, Integer logIndex, String amount0, String amount1) {}

    List<Row> snapshot(@Param("pool") IndexedPool pool, @Param("from") long from, @Param("to") long to,
                       @Param("limit") int limit);
}
