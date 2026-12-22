package dev.stocktokendesk.catalog;

import java.time.LocalDate;
import java.util.List;

public record FinancialCoverageReport(
        int totalAssets,
        int readyAssets,
        int fundProfileAssets,
        int noObservationAssets,
        int securityReviewRequiredAssets,
        int fundReviewRequiredAssets,
        List<Asset> assets) {

    public FinancialCoverageReport {
        assets = List.copyOf(assets);
    }

    public record Asset(
            int chainId,
            String contractAddress,
            String ticker,
            String tokenName,
            Status status,
            String securityStatus,
            String fundQualityStatus,
            String securityType,
            long verifiedMetricCount,
            LocalDate latestPeriodEnd,
            String reason) {
    }

    public enum Status {
        FINANCIAL_READY,
        NO_FINANCIAL_OBSERVATION,
        SECURITY_REVIEW_REQUIRED,
        FUND_REVIEW_REQUIRED,
        FUND_PROFILE_READY
    }
}
