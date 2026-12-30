package dev.stocktokendesk.catalog;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Instant;
import org.junit.jupiter.api.Test;

class AssetHomepageIdentityPresentationTest {
    @Test
    void enrichesFallbackWithVerifiedIdentityWithoutInventingBrandData() {
        CatalogSearch.Candidate token = new CatalogSearch.Candidate(4663,
                "0x1111111111111111111111111111111111111111", "uid-AAPL", "AAPL", "AAPL Stock Token",
                CatalogSearch.MappingStatus.REVIEW_REQUIRED);
        AssetPresentation fallback = AssetPresentationService.fallback(token);
        CompanyProfileObservation profile = new CompanyProfileObservation(4663, token.contractAddress(),
                "Apple", "Apple Inc.", "AAPL", null, null, null, null, "SECURITY_MASTER_REVIEW",
                "https://www.sec.gov/files/company_tickers.json", Instant.parse("2026-12-22T00:00:00Z"),
                CompanyProfileObservation.QualityStatus.VERIFIED);

        AssetPresentation result = AssetHomepageService.identityPresentation(fallback, profile);

        assertEquals("Apple", result.companyName());
        assertTrue(result.summary().contains("SECURITY_MASTER_REVIEW"));
        assertEquals("GENERIC_MARKET", result.motif());
        assertEquals(null, result.logoSrc());
        assertEquals(AssetPresentation.QualityStatus.FALLBACK, result.qualityStatus());
    }

}
