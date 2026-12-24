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
    @Test
    void preservesGeneratedMarkWhenEnrichingVerifiedIdentity() {
        CatalogSearch.Candidate token = new CatalogSearch.Candidate(4663,
                "0x2222222222222222222222222222222222222222", "uid-AAOI", "AAOI", "AAOI Stock Token",
                CatalogSearch.MappingStatus.REVIEW_REQUIRED);
        AssetPresentation fallback = new AssetPresentation(token.chainId(), token.contractAddress(), token.ticker(),
                "APPLIED OPTOELECTRONICS, INC.", "Exchange unavailable", "Asset context pending",
                "StockTokenDesk generated visual mark for AAOI.", "GENERATED_MARK", "/assets/brands/generated/aaoi.svg",
                new AssetPresentation.AssetTheme("generated-aaoi", "#7decf2", "#94c5f9", "#0f2324",
                        "hsla(183, 36%, 16%, 0.86)", "hsla(183, 72%, 72%, 0.28)", "#f3f6f7", "#a6c7c9", "DARK"),
                "Latest filing data is not connected", Instant.parse("2026-12-22T00:00:00Z"),
                AssetPresentation.QualityStatus.FALLBACK, "STOCKTOKENDESK_GENERATED_MARK", null,
                AssetPresentation.ReviewStatus.APPROVED, Instant.parse("2026-12-24T00:00:00Z"),
                "codex:test");
        CompanyProfileObservation profile = new CompanyProfileObservation(4663, token.contractAddress(),
                "Applied Optoelectronics", "APPLIED OPTOELECTRONICS, INC.", "AAOI", null, null, null, null,
                "SECURITY_MASTER_REVIEW", "internal://security-master-review", Instant.parse("2026-12-22T00:00:00Z"),
                CompanyProfileObservation.QualityStatus.VERIFIED);

        AssetPresentation result = AssetHomepageService.identityPresentation(fallback, profile);

        assertEquals("/assets/brands/generated/aaoi.svg", result.logoSrc());
        assertEquals("GENERATED_MARK", result.motif());
        assertEquals("STOCKTOKENDESK_GENERATED_MARK", result.sourceName());
        assertEquals(null, result.sourceUrl());
        assertTrue(result.summary().contains("internal ticker mark"));
    }

}
