package dev.stocktokendesk.catalog;

import java.time.Instant;

public record SecurityFundIdentity(
        int chainId,
        String contractAddress,
        String ticker,
        String registrantCik,
        String seriesId,
        String classId,
        String sourceName,
        String sourceUrl,
        Instant observedAt,
        QualityStatus qualityStatus,
        String reason) {

    public enum QualityStatus {
        VERIFIED,
        REVIEW_REQUIRED,
        UNAVAILABLE
    }
}
