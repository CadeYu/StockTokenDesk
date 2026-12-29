package dev.stocktokendesk.market.activity;

import dev.stocktokendesk.market.index.PoolProtocol;
import dev.stocktokendesk.chain.BlockNumberFormat;
import java.time.Instant;
import java.util.List;

public record PoolActivityResult(String source, long lastIndexedBlock, Instant lastIndexedAt, Instant lastSyncedAt,
        List<Swap> swaps, PoolActivityFreshnessBasis freshnessBasis, boolean recentWindowComplete,
        boolean recentWindowStarted, boolean recentWindowPending) {
    public PoolActivityResult(String source, long lastIndexedBlock, Instant lastIndexedAt, List<Swap> swaps,
            PoolActivityFreshnessBasis freshnessBasis) {
        this(source, lastIndexedBlock, lastIndexedAt, lastIndexedAt, swaps, freshnessBasis, false, false, false);
    }

    public PoolActivityResult(String source, long lastIndexedBlock, Instant lastIndexedAt, List<Swap> swaps) {
        this(source, lastIndexedBlock, lastIndexedAt, lastIndexedAt, swaps,
                PoolActivityFreshnessBasis.INDEXED_BLOCK, false, false, false);
    }

    public static PoolActivityResult empty(String source) {
        return new PoolActivityResult(source, PoolActivityDefaults.NO_INDEXED_BLOCK,
                PoolActivityDefaults.NO_OBSERVED_TIME, PoolActivityDefaults.NO_OBSERVED_TIME, List.of(),
                PoolActivityFreshnessBasis.INDEXED_BLOCK, false, false, false);
    }

    public boolean hasIndexedActivity() {
        return !PoolActivityDefaults.NO_OBSERVED_TIME.equals(lastIndexedAt);
    }
    public PoolActivityResult {
        if (source == null || source.isBlank()) {
            throw new IllegalArgumentException("source must not be blank");
        }
        if (!BlockNumberFormat.isValid(lastIndexedBlock)) {
            throw new IllegalArgumentException("lastIndexedBlock must not be negative");
        }
        if (lastIndexedAt == null) {
            throw new IllegalArgumentException("lastIndexedAt must not be null");
        }
        if (lastSyncedAt == null) {
            throw new IllegalArgumentException("lastSyncedAt must not be null");
        }
        if (swaps == null) {
            throw new IllegalArgumentException("swaps must not be null");
        }
        if (freshnessBasis == null) {
            throw new IllegalArgumentException("freshnessBasis must not be null");
        }
        swaps = List.copyOf(swaps);
    }

    public record Swap(String id, String poolId, PoolProtocol protocol, Instant observedAt, long blockNumber,
                String settlementAmountRaw) {
        public Swap {
            if (id == null || id.isBlank()) {
                throw new IllegalArgumentException("id must not be blank");
            }
            if (poolId == null || poolId.isBlank()) {
                throw new IllegalArgumentException("poolId must not be blank");
            }
            if (protocol == null) {
                throw new IllegalArgumentException("protocol must not be null");
            }
            if (observedAt == null) {
                throw new IllegalArgumentException("observedAt must not be null");
            }
            if (!BlockNumberFormat.isValid(blockNumber)) {
                throw new IllegalArgumentException("blockNumber must not be negative");
            }
            if (settlementAmountRaw == null || settlementAmountRaw.isBlank()) {
                throw new IllegalArgumentException("settlementAmountRaw must not be blank");
            }
        }
    }
}
