package dev.stocktokendesk.market.index;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import org.springframework.transaction.annotation.Transactional;

public class PoolSyncPersistenceService {
    private final PoolSyncJobRepository repository;
    private final PoolActivityAggregateRepository aggregates;

    PoolSyncPersistenceService(PoolSyncJobRepository repository, PoolActivityAggregateRepository aggregates) {
        this.repository = repository;
        this.aggregates = aggregates;
    }

    @Transactional
    public void commit(PoolSyncJob job, List<PoolSwapEvent> events, PoolCheckpoint checkpoint, Instant now, String owner) {
        for (PoolSwapEvent event : events) {
            if (repository.insertEvent(event) == 1) {
                aggregates.upsertHour(hour(event));
            }
        }
        if (job.jobType() == PoolSyncJobType.RECENT) {
            repository.upsertRecentCheckpoint(checkpoint, now);
        } else if (job.jobType().persistsCheckpoint()) {
            repository.upsertCheckpoint(checkpoint, now);
        }
        if (!PoolSyncPersistenceRules.isExpectedSingleRowUpdate(repository.complete(job.id(), owner, now, checkpoint.lastScannedAt()))) {
            throw new IllegalStateException(PoolSyncMessages.LEASE_LOST);
        }
    }

    private static PoolHourlyAggregate hour(PoolSwapEvent event) {
        return new PoolHourlyAggregate(event.chainId(), event.protocol(), event.poolId(), event.tokenAddress(),
                event.observedAt().truncatedTo(ChronoUnit.HOURS), event.settlementAmountRaw(), 1, event.observedAt());
    }
}
