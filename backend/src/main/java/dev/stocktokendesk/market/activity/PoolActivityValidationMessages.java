package dev.stocktokendesk.market.activity;

final class PoolActivityValidationMessages {
    static final String CHAIN_ID_REQUIRED = "chainId must be positive";
    static final String TOKEN_ADDRESS_REQUIRED = "tokenAddress must not be blank";
    static final String POOL_IDS_REQUIRED = "poolIds";
    static final String POOL_ID_REQUIRED = "poolIds must not contain blank values";
    static final String START_TIME_REQUIRED = "startTime";
    static final String END_TIME_REQUIRED = "endTime";
    static final String START_TIME_ORDER = "startTime must not be after endTime";
    static final String BUCKET_SECONDS_REQUIRED = "bucketSeconds must be positive";
    static final String SOURCE_REQUIRED = "source must not be blank";
    static final String LAST_INDEXED_BLOCK_REQUIRED = "lastIndexedBlock must not be negative";
    static final String LAST_INDEXED_AT_REQUIRED = "lastIndexedAt must not be null";
    static final String LAST_SYNCED_AT_REQUIRED = "lastSyncedAt must not be null";
    static final String SWAPS_REQUIRED = "swaps must not be null";
    static final String FRESHNESS_BASIS_REQUIRED = "freshnessBasis must not be null";
    static final String SWAP_ID_REQUIRED = "id must not be blank";
    static final String SWAP_POOL_ID_REQUIRED = "poolId must not be blank";
    static final String SWAP_PROTOCOL_REQUIRED = "protocol must not be null";
    static final String SWAP_OBSERVED_AT_REQUIRED = "observedAt must not be null";
    static final String SWAP_BLOCK_NUMBER_REQUIRED = "blockNumber must not be negative";
    static final String SWAP_SETTLEMENT_AMOUNT_REQUIRED = "settlementAmountRaw must not be blank";
    static final String SWAP_COUNT_REQUIRED = "swapCount must be positive";
    static final String INVALID_SNAPSHOT = "Invalid pool activity snapshot";
    static final String UNSUPPORTED_WINDOW_PREFIX = "Unsupported activity window: ";
    static final String INVALID_RESULT = "Invalid pool activity result";

    private PoolActivityValidationMessages() {
    }
}
