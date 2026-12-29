package dev.stocktokendesk.market.index;

import dev.stocktokendesk.chain.BlockNumberFormat;
import dev.stocktokendesk.chain.ChainIdFormat;

public record PoolLogQuery(
        int chainId,
        PoolProtocol protocol,
        String poolId,
        String tokenAddress,
        boolean settlementTokenIsToken0,
        long fromBlock,
        long toBlock) {
    public PoolLogQuery {
        if (!ChainIdFormat.isValid(chainId) || protocol == null || poolId == null || poolId.isBlank()
                || tokenAddress == null || tokenAddress.isBlank() || !BlockNumberFormat.isValid(fromBlock)
                || toBlock < fromBlock) {
            throw new IllegalArgumentException(PoolLogValidationMessages.INVALID_LOG_QUERY);
        }
    }
}
