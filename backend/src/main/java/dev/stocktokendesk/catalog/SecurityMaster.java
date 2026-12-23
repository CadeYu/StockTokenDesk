package dev.stocktokendesk.catalog;

import java.time.Instant;

public record SecurityMaster(
        int chainId,
        String contractAddress,
        String cik,
        String legalName,
        String sourceName,
        String sourceUrl,
        Instant observedAt,
        QualityStatus qualityStatus) {

    public enum QualityStatus {
        VERIFIED,
        REVIEW_REQUIRED,
        UNAVAILABLE
    }
}
