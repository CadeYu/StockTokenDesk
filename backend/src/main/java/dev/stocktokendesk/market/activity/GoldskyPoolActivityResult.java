package dev.stocktokendesk.market.activity;

import java.time.Instant;
import java.util.List;

public record GoldskyPoolActivityResult(String source, long lastIndexedBlock, Instant lastIndexedAt,
                                        List<Pool> pools, List<Boolean> coverage) {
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
        pools = List.copyOf(pools);
        coverage = List.copyOf(coverage);
    }

    public record Pool(String poolId, List<String> volumeRaw, List<Integer> swapCount) {
        public Pool {
            if (poolId == null || poolId.isBlank()) {
                throw new IllegalArgumentException("poolId must not be blank");
            }
            volumeRaw = List.copyOf(volumeRaw);
            swapCount = List.copyOf(swapCount);
        }
    }
}
