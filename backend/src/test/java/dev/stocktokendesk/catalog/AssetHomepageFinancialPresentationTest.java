package dev.stocktokendesk.catalog;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;

class AssetHomepageFinancialPresentationTest {
    @Test
    void preservesExplicitPolicyForEarlyStageIssuer() {
        FinancialPresentationPolicyMapper.Row policy = policy("NOT_YET_AVAILABLE", "Operating metrics are not available yet");

        AssetHomepageContext.FinancialPresentation result = AssetHomepageService.financialPresentation(
                List.of(), null, policy);

        assertEquals(AssetHomepageContext.DisplayStatus.NOT_YET_AVAILABLE, result.displayStatus());
        assertEquals("Operating metrics are not available yet", result.title());
    }

    @Test
    void preservesExplicitPolicyForUnsupportedCompanyFacts() {
        FinancialPresentationPolicyMapper.Row policy = policy("SOURCE_UNSUPPORTED", "Operating metrics are not mapped from this source");

        AssetHomepageContext.FinancialPresentation result = AssetHomepageService.financialPresentation(
                List.of(), null, policy);

        assertEquals(AssetHomepageContext.DisplayStatus.SOURCE_UNSUPPORTED, result.displayStatus());
    }

    @Test
    void keepsFundReviewSeparateFromMissingCompanyMetrics() {
        FinancialPresentationPolicyMapper.Row policy = policy("FUND_PROFILE_REVIEW_REQUIRED", "Fund identity pending");

        AssetHomepageContext.FinancialPresentation result = AssetHomepageService.financialPresentation(
                List.of(), null, policy);

        assertEquals(AssetHomepageContext.DisplayStatus.FUND_PROFILE_REVIEW_REQUIRED, result.displayStatus());
    }

    private static FinancialPresentationPolicyMapper.Row policy(String status, String title) {
        return new FinancialPresentationPolicyMapper.Row(4663,
                "0x1111111111111111111111111111111111111111", status, title,
                "Reason", "SEC Company Facts", "https://data.sec.gov", Timestamp.from(Instant.parse("2026-12-22T00:00:00Z")));
    }
}
