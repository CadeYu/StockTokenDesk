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
        UNAVAILABLE;

        static QualityStatus fromDatabase(String value) {
            try {
                return valueOf(value);
            } catch (IllegalArgumentException | NullPointerException failure) {
                throw new IllegalStateException(SecurityFundIdentityMessages.UNKNOWN_QUALITY_STATUS, failure);
            }
        }
    }
}
