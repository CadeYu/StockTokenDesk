package dev.stocktokendesk.market.range;

import dev.stocktokendesk.market.poolindex.IndexedPool;
import org.apache.ibatis.annotations.Param;

public interface TimeRangeMapper {
    record Guards(boolean pending, Long beforeHeight, Long afterHeight) {}

    Guards guards(@Param("pool") IndexedPool pool, @Param("from") long from, @Param("to") long to);
    int matchingBlocks(@Param("pool") IndexedPool pool, @Param("first") long first, @Param("last") long last,
                       @Param("from") long from, @Param("to") long to);
}
