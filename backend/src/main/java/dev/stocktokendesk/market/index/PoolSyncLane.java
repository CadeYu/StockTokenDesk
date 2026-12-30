package dev.stocktokendesk.market.index;

import java.util.List;

public enum PoolSyncLane {
    RECENT(List.of(PoolSyncJobType.RECENT)),
    BACKFILL(List.of(PoolSyncJobType.BACKFILL, PoolSyncJobType.INCREMENTAL));

    private final List<PoolSyncJobType> jobTypes;

    PoolSyncLane(List<PoolSyncJobType> jobTypes) {
        this.jobTypes = List.copyOf(jobTypes);
    }

    List<PoolSyncJobType> jobTypes() {
        return jobTypes;
    }
}
