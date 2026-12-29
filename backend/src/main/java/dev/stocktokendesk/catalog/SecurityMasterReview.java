package dev.stocktokendesk.catalog;

import java.time.Instant;
import java.util.List;

public record SecurityMasterReview(
        int chainId,
        String contractAddress,
        String ticker,
        String tokenName,
        CompanyProfileCandidate.CandidateStatus candidateStatus,
        String candidateCik,
        String candidateLegalName,
        String fundRegistrantCik,
        String fundSeriesId,
        String fundClassId,
        String fundQualityStatus,
        String securityType,
        String cik,
        String legalName,
        String displayName,
        String exchange,
        String sector,
        String industry,
        String website,
        List<String> sourceSet,
        ReviewStatus reviewStatus,
        String reviewer,
        String reason,
        Instant reviewedAt,
        Instant updatedAt,
        List<Event> events) {

    public SecurityMasterReview {
        sourceSet = List.copyOf(sourceSet);
        events = List.copyOf(events);
    }

    public enum ReviewStatus {
        PENDING,
        APPROVED,
        REJECTED,
        RETIRED;

        boolean canTransitionTo(ReviewStatus next) {
            return switch (this) {
                case PENDING -> next == APPROVED || next == REJECTED;
                case REJECTED, RETIRED -> next == PENDING;
                case APPROVED -> next == RETIRED;
            };
        }

        static ReviewStatus parse(String value) {
            try {
                return valueOf(value.toUpperCase(java.util.Locale.ROOT));
            } catch (IllegalArgumentException | NullPointerException failure) {
                throw new IllegalStateException(SecurityMasterReviewMessages.UNKNOWN_REVIEW_STATUS, failure);
            }
        }
    }

    public record Event(
            long eventId,
            String previousStatus,
            ReviewStatus nextStatus,
            String reviewer,
            String reason,
            Instant occurredAt) {
    }
}
