package dev.stocktokendesk.market.activity;

import dev.stocktokendesk.chain.ChainIdFormat;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Objects;

public record PoolActivityQuery(int chainId, String tokenAddress, List<String> poolIds, Instant startTime,
                                Instant endTime, int bucketSeconds) {
    public PoolActivityQuery {
        if (!ChainIdFormat.isValid(chainId)) {
            throw new IllegalArgumentException(PoolActivityValidationMessages.CHAIN_ID_REQUIRED);
        }
        if (tokenAddress == null || tokenAddress.isBlank()) {
            throw new IllegalArgumentException(PoolActivityValidationMessages.TOKEN_ADDRESS_REQUIRED);
        }
        Objects.requireNonNull(poolIds, PoolActivityValidationMessages.POOL_IDS_REQUIRED);
        for (String poolId : poolIds) {
            if (poolId == null || poolId.isBlank()) {
                throw new IllegalArgumentException(PoolActivityValidationMessages.POOL_ID_REQUIRED);
            }
        }
        poolIds = List.copyOf(poolIds);
        Objects.requireNonNull(startTime, PoolActivityValidationMessages.START_TIME_REQUIRED);
        Objects.requireNonNull(endTime, PoolActivityValidationMessages.END_TIME_REQUIRED);
        if (startTime.isAfter(endTime)) {
            throw new IllegalArgumentException(PoolActivityValidationMessages.START_TIME_ORDER);
        }
        if (bucketSeconds < PoolActivityDefaults.MIN_BUCKET_SECONDS) {
            throw new IllegalArgumentException(PoolActivityValidationMessages.BUCKET_SECONDS_REQUIRED);
        }
    }

    public Duration duration() {
        return Duration.between(startTime, endTime);
    }

}
