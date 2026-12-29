package dev.stocktokendesk.catalog;

public record CompanyProfileCandidateSyncReport(int total, int verified, int reviewRequired, int unavailable) {
    public static CompanyProfileCandidateSyncReport empty() {
        return new CompanyProfileCandidateSyncReport(0, 0, 0, 0);
    }
}
