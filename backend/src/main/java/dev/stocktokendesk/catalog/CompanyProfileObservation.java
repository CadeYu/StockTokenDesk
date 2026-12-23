package dev.stocktokendesk.catalog;

import java.time.Instant;

public record CompanyProfileObservation(
        int chainId,
        String contractAddress,
        String displayName,
        String legalName,
        String ticker,
        String exchange,
        String sector,
        String industry,
        String website,
        String source,
        String sourceUrl,
        Instant observedAt,
        QualityStatus qualityStatus) {

    public enum QualityStatus {
        CURATED,
        VERIFIED,
        UNAVAILABLE
    }
}
