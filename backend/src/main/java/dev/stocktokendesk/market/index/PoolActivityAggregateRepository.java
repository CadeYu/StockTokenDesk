package dev.stocktokendesk.market.index;

import org.apache.ibatis.annotations.Param;

public interface PoolActivityAggregateRepository {
    int upsertHour(@Param("aggregate") PoolHourlyAggregate aggregate);
}
