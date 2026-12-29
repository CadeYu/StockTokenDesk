package dev.stocktokendesk.catalog;

import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

final class FinancialMetricService {
    private final CatalogService catalog;
    private final FinancialMetricMapper mapper;

    FinancialMetricService(CatalogService catalog, FinancialMetricMapper mapper) {
        this.catalog = catalog;
        this.mapper = mapper;
    }

    List<FinancialMetricObservation> findAll(int chainId, String address) throws SQLException {
        return findAll(catalog.requireToken(chainId, address));
    }

    List<FinancialMetricObservation> findAll(CatalogSearch.Candidate token) {
        List<FinancialMetricObservation> observations = new java.util.ArrayList<>();
        for (FinancialMetricMapper.Row row : mapper.findAll(token.chainId(), token.normalizedAddress())) {
            observations.add(toObservation(row));
        }
        return observations;
    }

    private static FinancialMetricObservation toObservation(FinancialMetricMapper.Row row) {
        return new FinancialMetricObservation(row.chainId(), row.contractAddress(),
                row.metric(), row.value(), row.unit(),
                toLocalDate(row.periodStart()), toLocalDate(row.periodEnd()), row.fiscalPeriod(), row.source(), row.sourceType(),
                row.rawFactName(), row.accessionNumber(), row.sourceUrl(), Optional.ofNullable(row.observedAt()).map(timestamp -> timestamp.toInstant()).orElse(null),
                row.qualityStatus());
    }

    private static LocalDate toLocalDate(java.sql.Date date) {
        return Optional.ofNullable(date).map(java.sql.Date::toLocalDate).orElse(null);
    }
}
