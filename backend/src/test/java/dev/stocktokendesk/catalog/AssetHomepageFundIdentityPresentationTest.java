package dev.stocktokendesk.catalog;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;

class AssetHomepageFundIdentityPresentationTest {
    @Test
    void exposesReviewRequiredFundEvidenceWithoutPromotingItToVerified() {
        SecurityFundIdentityMapper.Row row = row(SecurityFundIdentity.QualityStatus.REVIEW_REQUIRED, "Exact mutual fund ticker match");

        AssetHomepageContext.FundIdentityPresentation result = AssetHomepageService.fundIdentityPresentation(row);

        assertEquals("SOXX", result.ticker());
        assertEquals("0001100663", result.registrantCik());
        assertEquals("S000004354", result.seriesId());
        assertEquals("C000012084", result.classId());
        assertEquals(SecurityFundIdentity.QualityStatus.REVIEW_REQUIRED, result.qualityStatus());
        assertEquals(AssetHomepageContext.Status.REVIEW_REQUIRED, result.displayStatus());
        assertEquals("Exact mutual fund ticker match", result.reason());
    }


    @Test
    void withholdsFundFinancialMetricsUntilFundIdentityIsApproved() {
        AssetHomepageContext.FundIdentityPresentation identity =
                AssetHomepageService.fundIdentityPresentation(row(SecurityFundIdentity.QualityStatus.REVIEW_REQUIRED, "Exact mutual fund ticker match"));
        FinancialMetricObservation metric = new FinancialMetricObservation(4663,
                "0x2222222222222222222222222222222222222222", FinancialMetricObservation.Metric.REVENUE,
                "100", "USD", null, LocalDate.parse("2026-09-30"), "Q3", "SEC Company Facts",
                FinancialMetricObservation.SourceType.REPORTED, "Revenue", "0000000000-00-000000",
                "https://www.sec.gov/Archives/edgar/data", Instant.parse("2026-12-22T00:00:00Z"),
                FinancialMetricObservation.QualityStatus.VERIFIED);

        AssetHomepageContext.SectionStatus result = AssetHomepageService.financialMetricsStatus(
                List.of(metric), identity);

        assertEquals(AssetHomepageContext.Status.REVIEW_REQUIRED, result.status());
        org.junit.jupiter.api.Assertions.assertTrue(result.reason().contains("fund identity"));
    }

    @Test
    void allowsFundFinancialMetricsAfterIdentityApproval() {
        AssetHomepageContext.FundIdentityPresentation identity =
                AssetHomepageService.fundIdentityPresentation(row(SecurityFundIdentity.QualityStatus.VERIFIED, "Approved fund identity"));

        AssetHomepageContext.SectionStatus result = AssetHomepageService.financialMetricsStatus(List.of(), identity);

        assertEquals(AssetHomepageContext.Status.AVAILABLE, result.status());
        assertTrue(result.reason().contains("not applicable"));
    }

    @Test
    void hidesFundMetricsEvenWhenStaleObservationsExist() {
        AssetHomepageContext.FundIdentityPresentation identity =
                AssetHomepageService.fundIdentityPresentation(row(SecurityFundIdentity.QualityStatus.VERIFIED, "Approved fund identity"));
        FinancialMetricObservation metric = new FinancialMetricObservation(4663,
                "0x2222222222222222222222222222222222222222", FinancialMetricObservation.Metric.REVENUE,
                "100", "USD", null, LocalDate.parse("2026-09-30"), "Q3", "SEC Company Facts",
                FinancialMetricObservation.SourceType.REPORTED, "Revenue", "0000000000-00-000000",
                "https://www.sec.gov/Archives/edgar/data", Instant.parse("2026-12-22T00:00:00Z"),
                FinancialMetricObservation.QualityStatus.VERIFIED);

        AssetHomepageContext.SectionStatus result = AssetHomepageService.financialMetricsStatus(List.of(metric), identity);

        assertEquals(AssetHomepageContext.Status.AVAILABLE, result.status());
        assertTrue(result.reason().contains("not applicable"));
    }

    @Test
    void returnsNullWhenNoFundIdentityExists() {
        assertNull(AssetHomepageService.fundIdentityPresentation(null));
    }

    private static SecurityFundIdentityMapper.Row row(SecurityFundIdentity.QualityStatus qualityStatus, String reason) {
        return new SecurityFundIdentityMapper.Row(4663,
                "0x2222222222222222222222222222222222222222", "SOXX", "0001100663",
                "S000004354", "C000012084", "SEC_COMPANY_TICKERS_MF",
                "https://www.sec.gov/files/company_tickers_mf.json",
                Timestamp.from(Instant.parse("2026-12-22T00:00:00Z")), qualityStatus, reason);
    }
}
