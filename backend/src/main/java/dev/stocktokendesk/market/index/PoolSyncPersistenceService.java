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
        if (job.jobType().persistsCheckpoint()) {
            repository.upsertCheckpoint(checkpoint, now);
        }
        if (!PoolSyncPersistenceRules.isExpectedSingleRowUpdate(repository.complete(job.id(), owner, now, checkpoint.lastScannedAt()))) {
            throw new IllegalStateException("Pool sync job lease was lost");
        }
    }
}
