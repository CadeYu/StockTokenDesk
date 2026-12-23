package dev.stocktokendesk.catalog;

import java.time.Instant;
import java.util.List;

public record AssetPresentationReview(
        int chainId,
        String contractAddress,
        String ticker,
        String companyName,
        AssetPresentation.ReviewStatus reviewStatus,
        String sourceName,
        String sourceUrl,
        Instant reviewedAt,
        String reviewedBy,
        Instant updatedAt,
        List<Event> events) {

    public AssetPresentationReview {
        events = List.copyOf(events);
    }

    public record Event(
            long eventId,
            String previousStatus,
            AssetPresentation.ReviewStatus nextStatus,
            String reviewer,
            String reason,
            Instant occurredAt) {
    }
}
