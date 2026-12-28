package dev.stocktokendesk.market.index;

public record PoolCheckpoint(
        int chainId,
        PoolProtocol protocol,
        String poolId,
        long lastScannedBlock,
        String lastScannedBlockHash,
        java.time.Instant lastScannedAt) {
}
