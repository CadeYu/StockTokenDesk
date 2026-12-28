package dev.stocktokendesk.market.index;

public record PoolLogQuery(
        int chainId,
        PoolProtocol protocol,
        String poolId,
        String tokenAddress,
        boolean settlementTokenIsToken0,
        long fromBlock,
        long toBlock) {
    public PoolLogQuery {
        if (chainId <= 0 || protocol == null || poolId == null || poolId.isBlank()
                || tokenAddress == null || tokenAddress.isBlank() || fromBlock < 0 || toBlock < fromBlock) {
            throw new IllegalArgumentException("Invalid pool log query");
        }
    }
}
