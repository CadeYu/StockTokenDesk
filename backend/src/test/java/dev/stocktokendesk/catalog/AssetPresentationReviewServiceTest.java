package dev.stocktokendesk.catalog;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class AssetPresentationReviewServiceTest {
    @Test
    void permitsOnlyTheControlledReviewTransitions() {
        assertTrue(AssetPresentation.ReviewStatus.DRAFT.canTransitionTo(AssetPresentation.ReviewStatus.APPROVED));
        assertTrue(AssetPresentation.ReviewStatus.DRAFT.canTransitionTo(AssetPresentation.ReviewStatus.REJECTED));
        assertTrue(AssetPresentation.ReviewStatus.APPROVED.canTransitionTo(AssetPresentation.ReviewStatus.RETIRED));
        assertTrue(AssetPresentation.ReviewStatus.RETIRED.canTransitionTo(AssetPresentation.ReviewStatus.DRAFT));
        assertFalse(AssetPresentation.ReviewStatus.APPROVED.canTransitionTo(AssetPresentation.ReviewStatus.DRAFT));
        assertFalse(AssetPresentation.ReviewStatus.REJECTED.canTransitionTo(AssetPresentation.ReviewStatus.APPROVED));
    }
    @Test
    void parsesPersistedReviewStatusStrictly() {
        assertEquals(AssetPresentation.ReviewStatus.APPROVED,
                AssetPresentation.ReviewStatus.fromDatabase("APPROVED"));
        assertThrows(IllegalStateException.class,
                () -> AssetPresentation.ReviewStatus.fromDatabase("UNKNOWN"));
    }

}
