package dev.stocktokendesk.market.index;

public enum PoolSyncJobType {
    BACKFILL(true),
    RECENT(false),
    INCREMENTAL(true);

    private final boolean checkpointed;

    PoolSyncJobType(boolean checkpointed) {
        this.checkpointed = checkpointed;
    }

    boolean persistsCheckpoint() {
        return checkpointed;
    }
}
