package dev.stocktokendesk.catalog;

import java.sql.SQLException;
import java.util.List;

final class FinancialCoverageService {
    private final FinancialCoverageMapper mapper;
    private final String adminToken;

    FinancialCoverageService(FinancialCoverageMapper mapper, String adminToken) {
        this.mapper = mapper;
        this.adminToken = adminToken == null ? "" : adminToken;
    }

    boolean isAuthorized(String token) {
        return !adminToken.isBlank() && token != null && adminToken.equals(token);
    }

    FinancialCoverageReport latest() throws SQLException {
        List<FinancialCoverageMapper.Row> rows = mapper.findLatest();
        List<FinancialCoverageReport.Asset> assets = rows.stream()
                .map(FinancialCoverageService::asset)
                .toList();
        return new FinancialCoverageReport(
                assets.size(),
                count(assets, FinancialCoverageReport.Status.FINANCIAL_READY),
                count(assets, FinancialCoverageReport.Status.NO_FINANCIAL_OBSERVATION),
                count(assets, FinancialCoverageReport.Status.SECURITY_REVIEW_REQUIRED),
                count(assets, FinancialCoverageReport.Status.FUND_REVIEW_REQUIRED),
                assets);
    }

    static FinancialCoverageReport.Status classify(String securityStatus, String fundQualityStatus,
                                                    long verifiedMetricCount) {
        if ("REVIEW_REQUIRED".equals(fundQualityStatus)) {
            return FinancialCoverageReport.Status.FUND_REVIEW_REQUIRED;
        }
        if (!"VERIFIED".equals(securityStatus)) {
            return FinancialCoverageReport.Status.SECURITY_REVIEW_REQUIRED;
        }
        if (verifiedMetricCount == 0) {
            return FinancialCoverageReport.Status.NO_FINANCIAL_OBSERVATION;
        }
        return FinancialCoverageReport.Status.FINANCIAL_READY;
    }

    private static FinancialCoverageReport.Asset asset(FinancialCoverageMapper.Row row) {
        return new FinancialCoverageReport.Asset(row.chainId(), row.contractAddress(), row.ticker(), row.tokenName(),
                classify(row.securityStatus(), row.fundQualityStatus(), row.verifiedMetricCount()),
                row.securityStatus(), row.fundQualityStatus(), row.verifiedMetricCount(),
                row.latestPeriodEnd() == null ? null : row.latestPeriodEnd().toLocalDate());
    }

    private static int count(List<FinancialCoverageReport.Asset> assets, FinancialCoverageReport.Status status) {
        return (int) assets.stream().filter(asset -> asset.status() == status).count();
    }
}
