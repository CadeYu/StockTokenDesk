package dev.stocktokendesk.catalog;

public record AssetCoverageSummary(long totalTokens, long themedAssets, long curatedCompanyProfiles,
                                   long verifiedFinancialMetricAssets, long fallbackAssets) {
    public AssetCoverageSummary {
        if (totalTokens < 0 || themedAssets < 0 || curatedCompanyProfiles < 0 || verifiedFinancialMetricAssets < 0
                || fallbackAssets < 0) {
            throw new IllegalArgumentException("Asset coverage counts cannot be negative");
        }
        if (themedAssets > totalTokens || curatedCompanyProfiles > totalTokens
                || verifiedFinancialMetricAssets > totalTokens || fallbackAssets > totalTokens) {
            throw new IllegalArgumentException("Asset coverage count exceeds total token count");
        }
    }
}
