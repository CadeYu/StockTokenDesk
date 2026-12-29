package dev.stocktokendesk.catalog;

final class FinancialMetricSyncMessages {
    static String syncFailed(FinancialMetricSyncReport report) {
        return "SEC Company Facts sync failed for " + report.failedAssets()
                + " assets after processing " + report.eligibleAssets()
                + " eligible assets: " + report.failures();
    }

    private FinancialMetricSyncMessages() {
    }
}
