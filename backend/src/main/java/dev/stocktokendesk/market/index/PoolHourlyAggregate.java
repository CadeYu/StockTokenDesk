package dev.stocktokendesk.market.index;

import java.time.Instant;

public record PoolHourlyAggregate(
        int chainId,
        PoolProtocol protocol,
        String poolId,
        String tokenAddress,
        Instant hourStart,
        String volumeRaw,
        int swapCount,
        Instant lastObservedAt) {
}
