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
        List<FinancialCoverageReport.Asset> assets = new java.util.ArrayList<>();
        for (FinancialCoverageMapper.Row row : rows) {
            assets.add(asset(row));
        }
        return new FinancialCoverageReport(
                assets.size(),
                count(assets, FinancialCoverageReport.Status.FINANCIAL_READY),
                count(assets, FinancialCoverageReport.Status.FUND_PROFILE_READY),
                count(assets, FinancialCoverageReport.Status.NO_FINANCIAL_OBSERVATION),
                count(assets, FinancialCoverageReport.Status.SECURITY_REVIEW_REQUIRED),
                count(assets, FinancialCoverageReport.Status.FUND_REVIEW_REQUIRED),
                assets);
    }

    static FinancialCoverageReport.Status classify(String securityStatus, String fundQualityStatus,
                                                    long verifiedMetricCount) {
        return classify(securityStatus, fundQualityStatus, null, verifiedMetricCount);
    }

    static FinancialCoverageReport.Status classify(String securityStatus, String fundQualityStatus,
                                                    String securityType, long verifiedMetricCount) {
        if (SecurityType.parse(securityType) == SecurityType.ETF) {
            return SecurityFundIdentity.QualityStatus.VERIFIED.name().equals(fundQualityStatus)
                    ? FinancialCoverageReport.Status.FUND_PROFILE_READY
                    : FinancialCoverageReport.Status.FUND_REVIEW_REQUIRED;
        }
        if (SecurityFundIdentity.QualityStatus.REVIEW_REQUIRED.name().equals(fundQualityStatus)) {
            return FinancialCoverageReport.Status.FUND_REVIEW_REQUIRED;
        }
        if (!SecurityMaster.QualityStatus.VERIFIED.name().equals(securityStatus)) {
            return FinancialCoverageReport.Status.SECURITY_REVIEW_REQUIRED;
        }
        if (verifiedMetricCount == 0) {
            return FinancialCoverageReport.Status.NO_FINANCIAL_OBSERVATION;
        }
        return FinancialCoverageReport.Status.FINANCIAL_READY;
    }

    private static FinancialCoverageReport.Asset asset(FinancialCoverageMapper.Row row) {
        return new FinancialCoverageReport.Asset(row.chainId(), row.contractAddress(), row.ticker(), row.tokenName(),
                classify(row.securityStatus(), row.fundQualityStatus(), row.securityType(), row.verifiedMetricCount()),
                row.securityStatus(), row.fundQualityStatus(), row.securityType(), row.verifiedMetricCount(),
                row.latestPeriodEnd() == null ? null : row.latestPeriodEnd().toLocalDate(),
                reason(row.securityType(), row.fundQualityStatus(), row.verifiedMetricCount()));
    }

    private static String reason(String securityType, String fundQualityStatus, long verifiedMetricCount) {
        if (SecurityType.parse(securityType) == SecurityType.ETF
                && SecurityFundIdentity.QualityStatus.VERIFIED.name().equals(fundQualityStatus)) {
            return "Fund identity is verified; company financial statements are not required for this asset.";
        }
        if (verifiedMetricCount == 0) {
            return "No confirmed SEC Company Facts observation is stored for this asset.";
        }
        return "Confirmed SEC Company Facts observations are available.";
    }

    private static int count(List<FinancialCoverageReport.Asset> assets, FinancialCoverageReport.Status status) {
        int total = 0;
        for (FinancialCoverageReport.Asset asset : assets) {
            if (asset.status() == status) {
                total++;
            }
        }
        return total;
    }
}
