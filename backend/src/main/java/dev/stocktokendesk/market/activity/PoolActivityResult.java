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
            throw new IllegalArgumentException(PoolActivityValidationMessages.SOURCE_REQUIRED);
        }
        if (!BlockNumberFormat.isValid(lastIndexedBlock)) {
            throw new IllegalArgumentException(PoolActivityValidationMessages.LAST_INDEXED_BLOCK_REQUIRED);
        }
        if (lastIndexedAt == null) {
            throw new IllegalArgumentException(PoolActivityValidationMessages.LAST_INDEXED_AT_REQUIRED);
        }
        if (lastSyncedAt == null) {
            throw new IllegalArgumentException(PoolActivityValidationMessages.LAST_SYNCED_AT_REQUIRED);
        }
        if (swaps == null) {
            throw new IllegalArgumentException(PoolActivityValidationMessages.SWAPS_REQUIRED);
        }
        if (freshnessBasis == null) {
            throw new IllegalArgumentException(PoolActivityValidationMessages.FRESHNESS_BASIS_REQUIRED);
        }
        swaps = List.copyOf(swaps);
    }

    public record Swap(String id, String poolId, PoolProtocol protocol, Instant observedAt, long blockNumber,
                String settlementAmountRaw, int swapCount) {
        public Swap(String id, String poolId, PoolProtocol protocol, Instant observedAt, long blockNumber,
                String settlementAmountRaw) {
            this(id, poolId, protocol, observedAt, blockNumber, settlementAmountRaw, 1);
        }

        public Swap {
            if (id == null || id.isBlank()) {
                throw new IllegalArgumentException(PoolActivityValidationMessages.SWAP_ID_REQUIRED);
            }
            if (poolId == null || poolId.isBlank()) {
                throw new IllegalArgumentException(PoolActivityValidationMessages.SWAP_POOL_ID_REQUIRED);
            }
            if (protocol == null) {
                throw new IllegalArgumentException(PoolActivityValidationMessages.SWAP_PROTOCOL_REQUIRED);
            }
            if (observedAt == null) {
                throw new IllegalArgumentException(PoolActivityValidationMessages.SWAP_OBSERVED_AT_REQUIRED);
            }
            if (!BlockNumberFormat.isValid(blockNumber)) {
                throw new IllegalArgumentException(PoolActivityValidationMessages.SWAP_BLOCK_NUMBER_REQUIRED);
            }
            if (settlementAmountRaw == null || settlementAmountRaw.isBlank()) {
                throw new IllegalArgumentException(PoolActivityValidationMessages.SWAP_SETTLEMENT_AMOUNT_REQUIRED);
            }
            if (swapCount < 1) {
                throw new IllegalArgumentException(PoolActivityValidationMessages.SWAP_COUNT_REQUIRED);
            }
        }
    }
}
