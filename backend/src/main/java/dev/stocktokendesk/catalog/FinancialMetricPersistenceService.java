package dev.stocktokendesk.catalog;

import java.sql.Date;
import java.sql.Timestamp;
import java.time.Instant;

final class FinancialMetricPersistenceService {
    private final FinancialMetricMapper mapper;

    FinancialMetricPersistenceService(FinancialMetricMapper mapper) {
        this.mapper = mapper;
    }

    void upsert(FinancialMetricObservation observation) {
        mapper.upsert(new FinancialMetricMapper.UpsertRow(observation.chainId(), observation.contractAddress(),
                observation.metric().name(), observation.value(), observation.unit(), toDate(observation.periodStart()),
                toDate(observation.periodEnd()), observation.fiscalPeriod(), observation.source(),
                observation.sourceType().name(), observation.rawFactName(), observation.accessionNumber(),
                observation.sourceUrl(), toTimestamp(observation.observedAt()), observation.qualityStatus().name()));
    }

    private static Date toDate(java.time.LocalDate date) {
        return date == null ? null : Date.valueOf(date);
    }

    private static Timestamp toTimestamp(Instant instant) {
        return instant == null ? null : Timestamp.from(instant);
    }
}
