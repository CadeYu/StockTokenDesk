package dev.stocktokendesk.market.poolindex;

import java.io.IOException;

final class PoolIndexFailures {
    private static final String INVALID_BLOCK_RANGE = "Invalid block range";
    private static final String INVALID_POOL_IDENTITY = "Invalid v3 pool identity";
    private static final String REQUESTED_START_OUTSIDE_WINDOW = "Requested start is outside the contiguous scan window";
    private static final String FORK_PREDATES_COVERAGE = "Fork predates coverage; rebuild from a trusted block in a fresh index database";
    private static final String UNKNOWN_VERIFIED_POOL = "Unknown verified v3 pool";
    private static final String MISSING_RPC_ENDPOINT_PREFIX = "Missing ";
    private static final String CHAIN_CHANGED_BEFORE_PREFIX = "Chain changed before block ";
    private static final String CHAIN_CHANGED_DURING_PREFIX = "Chain changed while reading block ";
    private static final String SCAN_RESUME_SUFFIX = "; resume the scan";

    private PoolIndexFailures() {
    }

    static IllegalArgumentException invalidBlockRange() {
        return new IllegalArgumentException(INVALID_BLOCK_RANGE);
    }

    static IllegalArgumentException invalidPoolIdentity() {
        return new IllegalArgumentException(INVALID_POOL_IDENTITY);
    }

    static IllegalArgumentException requestedStartOutsideWindow() {
        return new IllegalArgumentException(REQUESTED_START_OUTSIDE_WINDOW);
    }

    static IOException forkPredatesCoverage() {
        return new IOException(FORK_PREDATES_COVERAGE);
    }

    static IllegalArgumentException unknownVerifiedPool() {
        return new IllegalArgumentException(UNKNOWN_VERIFIED_POOL);
    }

    static IllegalArgumentException missingRpcEndpoint(String environmentVariable) {
        return new IllegalArgumentException(MISSING_RPC_ENDPOINT_PREFIX + environmentVariable);
    }

    static IOException chainChangedBefore(long height) {
        return new IOException(CHAIN_CHANGED_BEFORE_PREFIX + height + SCAN_RESUME_SUFFIX);
    }

    static IOException chainChangedDuring(long height) {
        return new IOException(CHAIN_CHANGED_DURING_PREFIX + height + SCAN_RESUME_SUFFIX);
    }
}
