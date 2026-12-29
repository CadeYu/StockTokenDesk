package dev.stocktokendesk.catalog;

import java.time.Instant;

public record AssetPresentation(
        int chainId,
        String contractAddress,
        String ticker,
        String companyName,
        String exchange,
        String sector,
        String summary,
        String motif,
        String logoSrc,
        AssetTheme theme,
        String filingLabel,
        Instant observedAt,
        QualityStatus qualityStatus,
        String sourceName,
        String sourceUrl,
        ReviewStatus reviewStatus,
        Instant reviewedAt,
        String reviewedBy) {

    public record AssetTheme(
            String id,
            String primaryColor,
            String accentColor,
            String backgroundColor,
            String panelColor,
            String borderColor,
            String textColor,
            String mutedColor,
            String contrastMode) {
    }

    public enum QualityStatus {
        VERIFIED,
        FALLBACK
    }

    public enum ReviewStatus {
        DRAFT,
        APPROVED,
        REJECTED,
        RETIRED;

        boolean canTransitionTo(ReviewStatus target) {
            return switch (this) {
                case DRAFT -> target == APPROVED || target == REJECTED;
                case REJECTED, RETIRED -> target == DRAFT;
                case APPROVED -> target == RETIRED;
            };
        }

        static ReviewStatus fromDatabase(String value) {
            try {
                return valueOf(value);
            } catch (IllegalArgumentException | NullPointerException failure) {
                throw new IllegalStateException(AssetPresentationReviewMessages.UNKNOWN_ASSET_PRESENTATION_REVIEW_STATUS, failure);
            }
        }

        static ReviewStatus fromInput(String value) {
            try {
                return valueOf(value.toUpperCase(java.util.Locale.ROOT));
            } catch (IllegalArgumentException | NullPointerException failure) {
                throw new IllegalArgumentException(AssetPresentationReviewMessages.UNKNOWN_ASSET_PRESENTATION_REVIEW_STATUS, failure);
            }
        }
    }
}
