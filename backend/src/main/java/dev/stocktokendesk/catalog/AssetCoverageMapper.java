package dev.stocktokendesk.catalog;

interface AssetCoverageMapper {
    record Row(Long totalTokens, Long themedAssets, Long curatedCompanyProfiles,
               Long verifiedFinancialMetricAssets) {
    }

    Row latestSnapshot();
}
