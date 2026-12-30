package dev.stocktokendesk.market.index;

import java.io.IOException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;

final class PoolIndexerScheduler {
    private static final Logger LOGGER = LoggerFactory.getLogger(PoolIndexerScheduler.class);

    private final PoolSyncCoordinator coordinator;
    private final PoolChainHeadCache chainHead;

    PoolIndexerScheduler(PoolSyncCoordinator coordinator, PoolChainHeadCache chainHead) {
        this.coordinator = coordinator;
        this.chainHead = chainHead;
    }

    @Scheduled(fixedDelayString = "${" + PoolIndexerDefaults.RECENT_SCHEDULE_INTERVAL_PROPERTY + ":"
            + PoolIndexerDefaults.RECENT_SCHEDULE_INTERVAL_MILLIS + "}",
            initialDelayString = "${" + PoolIndexerDefaults.RECENT_INITIAL_DELAY_PROPERTY + ":"
                    + PoolIndexerDefaults.RECENT_INITIAL_DELAY_MILLIS + "}")
    void scheduleRecent() {
        try {
            chainHead.refresh();
        } catch (IOException | RuntimeException failure) {
            LOGGER.warn("Pool chain head refresh failed", failure);
        }
        coordinator.ensureRecent();
    }

    @Scheduled(fixedDelayString = "${" + PoolIndexerDefaults.BACKFILL_SCHEDULE_INTERVAL_PROPERTY + ":"
            + PoolIndexerDefaults.BACKFILL_SCHEDULE_INTERVAL_MILLIS + "}",
            initialDelayString = "${" + PoolIndexerDefaults.BACKFILL_INITIAL_DELAY_PROPERTY + ":"
                    + PoolIndexerDefaults.BACKFILL_INITIAL_DELAY_MILLIS + "}")
    void scheduleBackfill() {
        coordinator.ensureBackfill();
    }
}
