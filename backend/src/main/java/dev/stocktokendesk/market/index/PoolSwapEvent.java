package dev.stocktokendesk.market.index;

import java.time.Instant;

public record PoolSwapEvent(
        int chainId,
        PoolProtocol protocol,
        String poolId,
        String tokenAddress,
        String transactionHash,
        int logIndex,
        long blockNumber,
        String blockHash,
        Instant observedAt,
        String settlementAmountRaw,
        String token0AmountRaw,
        String token1AmountRaw) {
}
