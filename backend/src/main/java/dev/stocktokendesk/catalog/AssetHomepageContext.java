package dev.stocktokendesk.catalog;

import java.time.Instant;
import java.util.List;

public record AssetHomepageContext(
        CatalogSearch.Candidate token,
        AssetPresentation presentation,
        String editorialSceneSrc,
        boolean issuerIdentityConflict,
        CompanyProfileObservation companyProfile,
        FundIdentityPresentation fundIdentity,
        List<FinancialMetricObservation> financialMetrics,
        FinancialPresentation financialPresentation,
        SectionStatus underlyingSecurity,
        SectionStatus presentationStatus,
        SectionStatus companyProfileStatus,
        SectionStatus financialMetricsStatus,
        SectionStatus filingStatus,
        SectionStatus poolDiscoveryStatus,
        SectionStatus tradingCapabilityStatus,
        SecCompanySnapshot secCompany,
        DataQualitySummary dataQuality) {

    public AssetHomepageContext {
        financialMetrics = List.copyOf(financialMetrics);
    }

    public record FinancialPresentation(
            DisplayStatus displayStatus,
            String title,
            String reason,
            String source,
            String sourceUrl,
            Instant observedAt) {
    }

    public record FundIdentityPresentation(
            String ticker,
            String registrantCik,
            String seriesId,
            String classId,
            String sourceName,
            String sourceUrl,
            Instant observedAt,
            SecurityFundIdentity.QualityStatus qualityStatus,
            Status displayStatus,
            String reason) {
    }

    public record SectionStatus(
            Status status,
            String source,
            String sourceUrl,
            Instant observedAt,
            String reason) {
    }

    public record DataQualitySummary(Status status, String reason) {
    }

    public enum DisplayStatus {
        AVAILABLE,
        NOT_YET_AVAILABLE,
        SOURCE_UNSUPPORTED,
        ISSUER_REVIEW_REQUIRED,
        FUND_PROFILE_REVIEW_REQUIRED,
        NOT_APPLICABLE_TO_FUND,
        DATA_STALE;

        static DisplayStatus fromDatabase(String value) {
            try {
                return valueOf(value);
            } catch (IllegalArgumentException | NullPointerException failure) {
                throw new IllegalStateException(AssetHomepageMessages.UNKNOWN_DISPLAY_STATUS, failure);
            }
        }
    }

    public enum Status {
        VERIFIED,
        CURATED,
        FALLBACK,
        AVAILABLE,
        UNAVAILABLE,
        REVIEW_REQUIRED,
        STALE
    }
}
