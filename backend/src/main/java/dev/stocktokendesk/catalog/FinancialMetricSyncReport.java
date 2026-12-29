package dev.stocktokendesk.catalog;

import java.util.List;

public record FinancialMetricSyncReport(
        int eligibleAssets,
        int synchronizedAssets,
        int noObservationAssets,
        int fundAssetsSkipped,
        int observationsWritten,
        List<String> failures) {

    public FinancialMetricSyncReport {
        failures = List.copyOf(failures);
    }

    public int failedAssets() {
        return failures.size();
    }

    public boolean hasFailures() {
        return !failures.isEmpty();
    }
}
