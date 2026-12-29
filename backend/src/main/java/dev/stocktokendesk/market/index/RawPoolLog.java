package dev.stocktokendesk.market.index;

import dev.stocktokendesk.chain.ChainIdFormat;

public record RawPoolLog(
        int chainId,
        PoolProtocol protocol,
        String poolId,
        String tokenAddress,
        boolean settlementTokenIsToken0,
        String transactionHash,
        int logIndex,
        long blockNumber,
        String blockHash,
        String data,
        String[] topics) {
    public RawPoolLog {
        if (!ChainIdFormat.isValid(chainId) || protocol == null || poolId == null || tokenAddress == null
                || transactionHash == null || blockHash == null || data == null || topics == null) {
            throw new IllegalArgumentException(PoolLogValidationMessages.INVALID_RAW_LOG);
        }
        topics = topics.clone();
    }

    @Override
    public String[] topics() {
        return topics.clone();
    }
}
