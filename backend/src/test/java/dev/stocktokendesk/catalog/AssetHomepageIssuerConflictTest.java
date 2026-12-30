package dev.stocktokendesk.catalog;

import static org.junit.jupiter.api.Assertions.*;

import java.sql.SQLException;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class AssetHomepageIssuerConflictTest {
    private static final String ADDRESS = "0x95052ddcd5DC25641657424A8Cf04834997E1730";

    private static CatalogSearch.Candidate token(int chain, String address) {
        return new CatalogSearch.Candidate(chain, address, "rhj-uid", "SATS", "EchoStar Stock Token",
                CatalogSearch.MappingStatus.VERIFIED);
    }

    private static Optional<SecurityMaster> master(String cik, String name) {
        return Optional.of(new SecurityMaster(4663, ADDRESS, cik, name, "local review", null, null,
                SecurityMaster.QualityStatus.VERIFIED));
    }

    @Test
    void withholdsIssuerContentBeforeReadingIssuerBackedSources() throws SQLException {
        AssetHomepageService homepage = new AssetHomepageService(null, null, null, null, null, null, null, null);
        AssetHomepageContext result = homepage.homepage(token(4663, ADDRESS), master("0001920406", "Strive, Inc."));
        assertTrue(result.issuerIdentityConflict());
        assertEquals(CatalogSearch.MappingStatus.REVIEW_REQUIRED, result.token().mappingStatus());
        assertEquals("EchoStar Stock Token", result.token().tokenName());
        assertEquals(AssetHomepageContext.Status.REVIEW_REQUIRED, result.underlyingSecurity().status());
        assertEquals(AssetHomepageContext.Status.REVIEW_REQUIRED, result.dataQuality().status());
        assertEquals(AssetHomepageContext.Status.REVIEW_REQUIRED, result.filingStatus().status());
        assertEquals(AssetPresentationService.fallback(result.token()), result.presentation());
        assertNull(result.editorialSceneSrc());
        assertEquals(CompanyProfileService.unavailable(result.token()), result.companyProfile());
        assertNull(result.fundIdentity());
        assertTrue(result.financialMetrics().isEmpty());
        assertEquals(AssetHomepageContext.DisplayStatus.ISSUER_REVIEW_REQUIRED, result.financialPresentation().displayStatus());
    }

    @Test
    void matchesWrongIdentityOrCikOnlyForTheObservedInstrument() {
        CatalogSearch.Candidate sats = token(4663, ADDRESS);
        Optional<SecurityMaster> strive = master("1920406", "Different label");
        assertTrue(AssetHomepageService.hasIssuerConflict(sats, strive));
        assertTrue(AssetHomepageService.hasIssuerConflict(sats, master(null, "Strive, Inc.")));
        assertFalse(AssetHomepageService.hasIssuerConflict(sats, master("0001415404", "EchoStar Corporation")));
        assertFalse(AssetHomepageService.hasIssuerConflict(sats, Optional.empty()));
        assertFalse(AssetHomepageService.hasIssuerConflict(token(1, ADDRESS), strive));
        assertFalse(AssetHomepageService.hasIssuerConflict(token(4663, "0x1111111111111111111111111111111111111111"), strive));
    }
}
