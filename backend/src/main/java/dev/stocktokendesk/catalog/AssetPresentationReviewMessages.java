package dev.stocktokendesk.catalog;

final class AssetPresentationReviewMessages {
    static final String UNKNOWN_REVIEW_STATUS = "Unknown review status";
    static final String UNKNOWN_ASSET_PRESENTATION_REVIEW_STATUS = "Unknown asset presentation review status";
    static final String INVALID_STORED_THEME = "Invalid stored asset presentation theme";
    static final String ASSET_PRESENTATION_NOT_FOUND = "Asset presentation not found";
    static final String REVIEWER_REQUIRED = "Reviewer is required";
    static final String REVIEW_REASON_REQUIRED = "Review reason is required";
    static final String REVIEW_STATE_EVENT_MISMATCH = "Review transition did not update exactly one state and event";
    static final String REVIEW_RESULT_MISSING = "Review transition returned no result";
    static final String REVIEW_STATE_DISAPPEARED = "Review state disappeared during transition";
    static final String QUEUE_FAILURE = "Asset presentation review queue failed";
    static final String LOOKUP_FAILURE = "Asset presentation review lookup failed";
    static final String TRANSITION_FAILURE = "Asset presentation review transition failed";

    private AssetPresentationReviewMessages() {
    }

    static String invalidTransition(AssetPresentation.ReviewStatus currentStatus,
                                    AssetPresentation.ReviewStatus targetStatus) {
        return "Invalid asset presentation review transition: " + currentStatus + " -> " + targetStatus;
    }
}
