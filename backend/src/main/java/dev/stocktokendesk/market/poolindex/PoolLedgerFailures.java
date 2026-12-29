package dev.stocktokendesk.market.poolindex;

import java.io.IOException;
import java.sql.SQLException;

final class PoolLedgerFailures {
    private static final String MAPPER_CALL_FAILED = "Pool ledger mapper call failed";
    private static final String WRITER_LOCK_UNAVAILABLE = "Cannot acquire the pool ledger writer lock";
    private static final String NEGATIVE_BLOCK_HEIGHT = "Negative block height";
    private static final String EXPECTED_BLOCK_TIMESTAMP = "Expected block timestamp";
    private static final String CONFLICTING_BLOCK_REPLAY = "Conflicting block replay";
    private static final String CONFLICTING_SWAP_REPLAY = "Conflicting swap replay";
    private static final String BLOCK_NOT_EXTENDING_TIP = "Block does not extend the committed tip";
    private static final String BLOCK_TIMESTAMP_PRECEDES_PARENT = "Block timestamp precedes parent";
    private static final String REPORT_CURSOR_CLOSE_FAILED = "Cannot close the pool report cursor";
    private static final String WRITER_LOCK_LOST = "Pool ledger writer lock was lost";

    private PoolLedgerFailures() {
    }

    static SQLException mapperCallFailed(Throwable cause) {
        return new SQLException(MAPPER_CALL_FAILED, cause);
    }

    static SQLException writerLockUnavailable() {
        return new SQLException(WRITER_LOCK_UNAVAILABLE);
    }

    static IllegalArgumentException negativeBlockHeight() {
        return new IllegalArgumentException(NEGATIVE_BLOCK_HEIGHT);
    }

    static IllegalArgumentException expectedBlockTimestamp() {
        return new IllegalArgumentException(EXPECTED_BLOCK_TIMESTAMP);
    }

    static SQLException conflictingBlockReplay() {
        return new SQLException(CONFLICTING_BLOCK_REPLAY);
    }

    static SQLException conflictingSwapReplay() {
        return new SQLException(CONFLICTING_SWAP_REPLAY);
    }

    static SQLException blockNotExtendingTip() {
        return new SQLException(BLOCK_NOT_EXTENDING_TIP);
    }

    static SQLException blockTimestampPrecedesParent() {
        return new SQLException(BLOCK_TIMESTAMP_PRECEDES_PARENT);
    }

    static SQLException reportCursorCloseFailed(IOException cause) {
        return new SQLException(REPORT_CURSOR_CLOSE_FAILED, cause);
    }

    static SQLException writerLockLost() {
        return new SQLException(WRITER_LOCK_LOST);
    }
}
