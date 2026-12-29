package dev.stocktokendesk.catalog;

import java.sql.SQLException;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

final class AssetCoverageService {
    private static final long EMPTY_COUNT = 0L;
    private final AssetCoverageMapper mapper;

    AssetCoverageService(AssetCoverageMapper mapper) {
        this.mapper = mapper;
    }

    AssetCoverageSummary latestSnapshot() throws SQLException {
        AssetCoverageMapper.Row row = mapper.latestSnapshot();
        if (row == null || row.totalTokens() == null) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Catalog snapshot unavailable");
        }
        long totalTokens = row.totalTokens();
        long themedAssets = countOrZero(row.themedAssets());
        long curatedCompanyProfiles = countOrZero(row.curatedCompanyProfiles());
        long verifiedFinancialMetricAssets = countOrZero(row.verifiedFinancialMetricAssets());
        return new AssetCoverageSummary(totalTokens, themedAssets, curatedCompanyProfiles,
                verifiedFinancialMetricAssets, totalTokens - themedAssets);
    }

    private static long countOrZero(Long count) {
        return count == null ? EMPTY_COUNT : count;
    }
}
