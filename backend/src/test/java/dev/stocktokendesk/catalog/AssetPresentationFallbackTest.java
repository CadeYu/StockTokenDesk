package dev.stocktokendesk.catalog;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.Test;

class AssetPresentationFallbackTest {
    @Test
    void derivesStableThemeFromTokenIdentityWithoutInventingCompanyFacts() {
        CatalogSearch.Candidate token = candidate("0x1111111111111111111111111111111111111111", "UNKNOWN");
        CatalogSearch.Candidate sameIdentityWithDifferentAddressCase = candidate(
                "0X1111111111111111111111111111111111111111", "CHANGED");

        AssetPresentation first = AssetPresentationService.fallback(token);
        AssetPresentation second = AssetPresentationService.fallback(sameIdentityWithDifferentAddressCase);

        assertEquals("generic-teal", first.theme().id());
        assertEquals(first.theme(), second.theme());
        assertEquals("GENERIC_MARKET", first.motif());
        assertNull(first.logoSrc());
        assertEquals(AssetPresentation.QualityStatus.FALLBACK, first.qualityStatus());
        assertEquals("Underlying company context unavailable", first.companyName());
    }

    @Test
    void differentTokenIdentitiesCanReceiveDifferentGenericThemes() {
        CatalogSearch.Candidate firstToken = candidate("0x1111111111111111111111111111111111111111", "SAME");
        CatalogSearch.Candidate secondToken = candidate("0x2222222222222222222222222222222222222222", "SAME");

        assertNotEquals(AssetPresentationService.fallback(firstToken).theme().id(),
                AssetPresentationService.fallback(secondToken).theme().id());
    }

    private static CatalogSearch.Candidate candidate(String address, String ticker) {
        return new CatalogSearch.Candidate(4663, address, "uid-" + ticker, ticker, ticker + " Stock Token", CatalogSearch.MappingStatus.REVIEW_REQUIRED);
    }
}
