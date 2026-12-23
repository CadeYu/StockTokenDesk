package dev.stocktokendesk.catalog;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class AssetHomepageQualityTest {
    @Test
    void doesNotReportVerifiedWhenTokenMappingRequiresReview() {
        CatalogSearch.Candidate token = new CatalogSearch.Candidate(4663,
                "0x1111111111111111111111111111111111111111", "uid-AAPL", "AAPL", "Apple Stock Token",
                CatalogSearch.MappingStatus.REVIEW_REQUIRED);
        AssetHomepageContext.SectionStatus verified = new AssetHomepageContext.SectionStatus(
                AssetHomepageContext.Status.VERIFIED, "SEC", "https://www.sec.gov", null, "Verified");

        AssetHomepageContext.DataQualitySummary result = AssetHomepageService.overallQuality(
                token, verified, verified, verified, verified, null);

        assertEquals(AssetHomepageContext.Status.REVIEW_REQUIRED, result.status());
        assertEquals("Token-to-security mapping is not fully approved.", result.reason());
    }
    @Test
    void reportsVerifiedWhenTokenAndSectionsAreApproved() {
        CatalogSearch.Candidate token = new CatalogSearch.Candidate(4663,
                "0x2222222222222222222222222222222222222222", "uid-RBLX", "RBLX", "Roblox Stock Token",
                CatalogSearch.MappingStatus.VERIFIED);
        AssetHomepageContext.SectionStatus verified = new AssetHomepageContext.SectionStatus(
                AssetHomepageContext.Status.VERIFIED, "SEC", "https://www.sec.gov", null, "Verified");

        AssetHomepageContext.DataQualitySummary result = AssetHomepageService.overallQuality(
                token, verified, verified, verified, verified, null);

        assertEquals(AssetHomepageContext.Status.VERIFIED, result.status());
    }

}
