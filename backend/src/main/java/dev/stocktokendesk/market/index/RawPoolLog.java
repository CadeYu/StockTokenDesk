package dev.stocktokendesk.market.index;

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
        if (chainId <= 0 || protocol == null || poolId == null || tokenAddress == null
                || transactionHash == null || blockHash == null || data == null || topics == null) {
            throw new IllegalArgumentException("Invalid raw pool log");
        }
        topics = topics.clone();
    }

    @Override
    public String[] topics() {
        return topics.clone();
    }
}
