package dev.stocktokendesk.catalog;

import java.util.List;

record SecurityFundReviewEvidence(
        String ticker,
        String registrantCik,
        String registrantName,
        String seriesName,
        List<String> sourceUrls) {

    SecurityFundReviewEvidence {
        sourceUrls = List.copyOf(sourceUrls);
    }
}
