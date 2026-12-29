package dev.stocktokendesk.catalog;

public record SecurityFundIdentitySyncReport(int totalAssets, int matched, int ambiguous, int skipped) {
    public static SecurityFundIdentitySyncReport empty() {
        return new SecurityFundIdentitySyncReport(0, 0, 0, 0);
    }
}
