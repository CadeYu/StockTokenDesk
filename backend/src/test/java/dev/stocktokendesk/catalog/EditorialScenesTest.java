package dev.stocktokendesk.catalog;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.Test;

class EditorialScenesTest {
    private static final String AAOI = "0x521cf887e6531c6f667b5bc4d896e5d9bfe8eb2e";

    @Test
    void choosesIllustrationOnlyForTheReviewedDeployment() {
        assertEquals("/assets/scenes/aaoi.svg", scene(4663, "AAOI", CatalogSearch.MappingStatus.VERIFIED));
        assertNull(scene(1, "AAOI", CatalogSearch.MappingStatus.VERIFIED));
        assertNull(scene(4663, "ANET", CatalogSearch.MappingStatus.VERIFIED));
        assertNull(scene(4663, "AAOI", CatalogSearch.MappingStatus.REVIEW_REQUIRED));
    }

    private static String scene(int chain, String ticker, CatalogSearch.MappingStatus status) {
        return EditorialScenes.forToken(new CatalogSearch.Candidate(chain, AAOI, "", ticker, "", status));
    }
}
