package dev.stocktokendesk.market.index;

import java.time.Instant;
import java.util.List;
import org.springframework.transaction.annotation.Transactional;

public class PoolSyncPersistenceService {
    private final PoolSyncJobRepository repository;

    PoolSyncPersistenceService(PoolSyncJobRepository repository) {
        this.repository = repository;
    }

    @Transactional
    public void commit(PoolSyncJob job, List<PoolSwapEvent> events, PoolCheckpoint checkpoint, Instant now, String owner) {
        for (PoolSwapEvent event : events) {
            repository.insertEvent(event);
        }
        if (job.jobType() != PoolSyncJobType.RECENT) {
            repository.upsertCheckpoint(checkpoint, now);
        }
        if (repository.complete(job.id(), owner, now, checkpoint.lastScannedAt()) != PoolSyncPersistenceRules.EXPECTED_SINGLE_ROW_UPDATE) {
            throw new IllegalStateException("Pool sync job lease was lost");
        }
    }
}
