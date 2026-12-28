package dev.stocktokendesk.market.activity;

import java.time.Instant;
import java.util.List;

public record GoldskyPoolActivityResult(String source, long lastIndexedBlock, Instant lastIndexedAt,
        List<Swap> swaps) {
    public GoldskyPoolActivityResult {
        if (source == null || source.isBlank()) {
            throw new IllegalArgumentException("source must not be blank");
        }
        if (lastIndexedBlock < 0) {
            throw new IllegalArgumentException("lastIndexedBlock must not be negative");
        }
        if (lastIndexedAt == null) {
            throw new NullPointerException("lastIndexedAt");
        }
        swaps = List.copyOf(swaps);
    }

    public record Swap(String id, String poolId, String protocol, Instant observedAt, long blockNumber,
            String settlementAmountRaw) {
        public Swap {
            if (id == null || id.isBlank()) {
                throw new IllegalArgumentException("id must not be blank");
            }
            if (poolId == null || poolId.isBlank()) {
                throw new IllegalArgumentException("poolId must not be blank");
            }
            if (protocol == null || protocol.isBlank()) {
                throw new IllegalArgumentException("protocol must not be blank");
            }
            if (observedAt == null) {
                throw new NullPointerException("observedAt");
            }
            if (blockNumber < 0) {
                throw new IllegalArgumentException("blockNumber must not be negative");
            }
            if (settlementAmountRaw == null || settlementAmountRaw.isBlank()) {
                throw new IllegalArgumentException("settlementAmountRaw must not be blank");
            }
        }
    }
}
