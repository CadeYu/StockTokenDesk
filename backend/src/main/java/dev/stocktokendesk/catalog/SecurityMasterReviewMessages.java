package dev.stocktokendesk.catalog;

final class SecurityMasterReviewMessages {
    static final String REVIEW_FAILURE = "Security master review failed";
    static final String QUEUE_FAILURE = "Security master review queue failed";
    static final String LOOKUP_FAILURE = "Security master review lookup failed";
    static final String INVALID_SOURCE_SET = "Invalid security review source set";
    static final String SOURCE_SET_SERIALIZATION_FAILED = "Security review source set cannot be serialized";
    static final String INVALID_CONTRACT_ADDRESS = "Invalid contract address";
    static final String ETF_IDENTITY_REQUIRED = "ETF approval requires SEC mutual fund identity evidence";
    static final String ETF_DISPLAY_NAME_REQUIRED = "ETF approval requires a display name";
    static final String ETF_CIK_MISMATCH = "ETF approval CIK must match the SEC mutual fund registrant CIK";
    static final String ETF_SOURCE_REQUIRED = "ETF approval requires SEC mutual fund evidence in sourceSet";
    static final String ETF_IDENTITY_UNAVAILABLE = "ETF approval cannot use unavailable fund identity evidence";
    static final String ETF_IDENTITY_REQUIRED_FOR_REVIEW = "ETF review requires a persisted fund identity";
    static final String ETF_IDENTITY_UPDATE_FAILED = "ETF fund identity could not be updated";
    static final String REVIEW_REQUEST_REQUIRED = "Target status, reviewer, and reason are required";
    static final String UNKNOWN_SECURITY_TYPE = "Unknown security type";
    static final String UNKNOWN_REVIEW_STATUS = "Unknown security review status";
    static final String APPROVED_PUBLICATION_REQUIREMENTS =
            "Approved publication requires a ten-digit CIK, legal name, and source set";

    private SecurityMasterReviewMessages() {
    }

    static String invalidTransition(SecurityMasterReview.ReviewStatus previous,
                                    SecurityMasterReview.ReviewStatus next) {
        return "Invalid security master review transition: " + previous + " -> " + next;
    }
}
