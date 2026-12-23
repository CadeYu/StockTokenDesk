package dev.stocktokendesk.catalog;

import java.time.Instant;

public record CompanyProfileCandidate(
        int chainId,
        String contractAddress,
        String ticker,
        String tokenName,
        CandidateStatus candidateStatus,
        String cik,
        String legalName,
        String sourceName,
        String sourceUrl,
        Instant observedAt,
        String reason) {

    public enum CandidateStatus {
        VERIFIED,
        REVIEW_REQUIRED,
        UNAVAILABLE
    }
}
