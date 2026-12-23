package dev.stocktokendesk.catalog;

import java.time.Instant;
import java.time.LocalDate;

public record FinancialMetricObservation(
        int chainId,
        String contractAddress,
        Metric metric,
        String value,
        String unit,
        LocalDate periodStart,
        LocalDate periodEnd,
        String fiscalPeriod,
        String source,
        SourceType sourceType,
        String rawFactName,
        String accessionNumber,
        String sourceUrl,
        Instant observedAt,
        QualityStatus qualityStatus) {

    public enum Metric {
        REVENUE,
        NET_INCOME,
        EPS,
        OPERATING_MARGIN
    }

    public enum SourceType {
        REPORTED,
        DERIVED
    }

    public enum QualityStatus {
        VERIFIED,
        UNAVAILABLE
    }
}
