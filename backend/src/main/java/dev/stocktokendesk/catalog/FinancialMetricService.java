package dev.stocktokendesk.catalog;

import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

final class FinancialMetricService {
    private final CatalogService catalog;
    private final FinancialMetricMapper mapper;

    FinancialMetricService(CatalogService catalog, FinancialMetricMapper mapper) {
        this.catalog = catalog;
        this.mapper = mapper;
    }

    List<FinancialMetricObservation> findAll(int chainId, String address) throws SQLException {
        CatalogSearch.Result result = catalog.token(chainId, address);
        if (result.status() == CatalogSearch.Status.NO_SNAPSHOT) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Catalog snapshot unavailable");
        }
        if (result.status() == CatalogSearch.Status.NO_MATCH || result.candidates().isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Unknown token");
        }
        CatalogSearch.Candidate token = result.candidates().getFirst();
        String normalizedAddress = token.contractAddress().toLowerCase(Locale.ROOT);
        List<FinancialMetricObservation> observations = new java.util.ArrayList<>();
        for (FinancialMetricMapper.Row row : mapper.findAll(token.chainId(), normalizedAddress)) {
            observations.add(toObservation(row));
        }
        return observations;
    }

    private static FinancialMetricObservation toObservation(FinancialMetricMapper.Row row) {
        return new FinancialMetricObservation(row.chainId(), row.contractAddress(),
                FinancialMetricObservation.Metric.valueOf(row.metric()), row.value(), row.unit(),
                toLocalDate(row.periodStart()), toLocalDate(row.periodEnd()), row.fiscalPeriod(), row.source(), FinancialMetricObservation.SourceType.valueOf(row.sourceType()),
                row.rawFactName(), row.accessionNumber(), row.sourceUrl(), Optional.ofNullable(row.observedAt()).map(timestamp -> timestamp.toInstant()).orElse(null),
                FinancialMetricObservation.QualityStatus.valueOf(row.qualityStatus()));
    }

    private static LocalDate toLocalDate(java.sql.Date date) {
        return Optional.ofNullable(date).map(java.sql.Date::toLocalDate).orElse(null);
    }
}
