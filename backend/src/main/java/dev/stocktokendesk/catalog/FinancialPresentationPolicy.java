package dev.stocktokendesk.catalog;

import java.time.Instant;

public record FinancialPresentationPolicy(
        int chainId,
        String contractAddress,
        String displayStatus,
        String title,
        String reason,
        String source,
        String sourceUrl,
        Instant observedAt) {
}
