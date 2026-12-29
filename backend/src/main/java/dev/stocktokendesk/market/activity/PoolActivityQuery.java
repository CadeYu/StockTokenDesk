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
            throw new IllegalArgumentException("chainId must be positive");
        }
        if (tokenAddress == null || tokenAddress.isBlank()) {
            throw new IllegalArgumentException("tokenAddress must not be blank");
        }
        Objects.requireNonNull(poolIds, "poolIds");
        for (String poolId : poolIds) {
            if (poolId == null || poolId.isBlank()) {
                throw new IllegalArgumentException("poolIds must not contain blank values");
            }
        }
        poolIds = List.copyOf(poolIds);
        Objects.requireNonNull(startTime, "startTime");
        Objects.requireNonNull(endTime, "endTime");
        if (startTime.isAfter(endTime)) {
            throw new IllegalArgumentException("startTime must not be after endTime");
        }
        if (bucketSeconds < PoolActivityDefaults.MIN_BUCKET_SECONDS) {
            throw new IllegalArgumentException("bucketSeconds must be positive");
        }
    }

    public Duration duration() {
        return Duration.between(startTime, endTime);
    }

    public long durationHours() {
        return duration().toHours();
    }
}
