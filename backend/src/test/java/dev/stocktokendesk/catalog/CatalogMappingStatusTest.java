package dev.stocktokendesk.catalog;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class CatalogMappingStatusTest {
    @Test
    void treatsMissingAndUnknownMappingStatusAsReviewRequired() {
        assertEquals(CatalogSearch.MappingStatus.REVIEW_REQUIRED, CatalogSearch.MappingStatus.parse(null));
        assertEquals(CatalogSearch.MappingStatus.REVIEW_REQUIRED, CatalogSearch.MappingStatus.parse(""));
        assertEquals(CatalogSearch.MappingStatus.REVIEW_REQUIRED, CatalogSearch.MappingStatus.parse("unexpected"));
    }

    @Test
    void parsesKnownMappingStatusWithoutCaseSensitivity() {
        assertEquals(CatalogSearch.MappingStatus.VERIFIED, CatalogSearch.MappingStatus.parse("verified"));
        assertEquals(CatalogSearch.MappingStatus.UNAVAILABLE, CatalogSearch.MappingStatus.parse("UNAVAILABLE"));
    }
}
