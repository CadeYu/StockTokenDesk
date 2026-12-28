package dev.stocktokendesk.catalog;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class AssetPresentationReviewServiceTest {
    @Test
    void permitsOnlyTheControlledReviewTransitions() {
        assertTrue(AssetPresentationReviewService.canTransition(
                AssetPresentation.ReviewStatus.DRAFT, AssetPresentation.ReviewStatus.APPROVED));
        assertTrue(AssetPresentationReviewService.canTransition(
                AssetPresentation.ReviewStatus.DRAFT, AssetPresentation.ReviewStatus.REJECTED));
        assertTrue(AssetPresentationReviewService.canTransition(
                AssetPresentation.ReviewStatus.APPROVED, AssetPresentation.ReviewStatus.RETIRED));
        assertTrue(AssetPresentationReviewService.canTransition(
                AssetPresentation.ReviewStatus.RETIRED, AssetPresentation.ReviewStatus.DRAFT));
        assertFalse(AssetPresentationReviewService.canTransition(
                AssetPresentation.ReviewStatus.APPROVED, AssetPresentation.ReviewStatus.DRAFT));
        assertFalse(AssetPresentationReviewService.canTransition(
                AssetPresentation.ReviewStatus.REJECTED, AssetPresentation.ReviewStatus.APPROVED));
    }
    @Test
    void parsesPersistedReviewStatusStrictly() {
        assertEquals(AssetPresentation.ReviewStatus.APPROVED,
                AssetPresentation.ReviewStatus.fromDatabase("APPROVED"));
        assertThrows(IllegalStateException.class,
                () -> AssetPresentation.ReviewStatus.fromDatabase("UNKNOWN"));
    }

}
