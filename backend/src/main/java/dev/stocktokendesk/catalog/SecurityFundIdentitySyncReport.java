package dev.stocktokendesk.catalog;

public record SecurityFundIdentitySyncReport(int totalAssets, int matched, int ambiguous, int skipped) {
}
