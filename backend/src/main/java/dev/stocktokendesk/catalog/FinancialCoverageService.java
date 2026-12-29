package dev.stocktokendesk.catalog;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

final class FinancialCoverageService {
    private static final long MIN_VERIFIED_METRIC_COUNT = 1L;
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
        List<FinancialCoverageReport.Asset> assets = new ArrayList<>();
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

    static FinancialCoverageReport.Status classify(SecurityMaster.QualityStatus securityStatus,
            SecurityFundIdentity.QualityStatus fundQualityStatus, SecurityType securityType,
            long verifiedMetricCount) {
        if (securityType == SecurityType.ETF) {
            return fundQualityStatus == SecurityFundIdentity.QualityStatus.VERIFIED
                    ? FinancialCoverageReport.Status.FUND_PROFILE_READY
                    : FinancialCoverageReport.Status.FUND_REVIEW_REQUIRED;
        }
        if (fundQualityStatus == SecurityFundIdentity.QualityStatus.REVIEW_REQUIRED) {
            return FinancialCoverageReport.Status.FUND_REVIEW_REQUIRED;
        }
        if (securityStatus != SecurityMaster.QualityStatus.VERIFIED) {
            return FinancialCoverageReport.Status.SECURITY_REVIEW_REQUIRED;
        }
        if (!hasVerifiedMetrics(verifiedMetricCount)) {
            return FinancialCoverageReport.Status.NO_FINANCIAL_OBSERVATION;
        }
        return FinancialCoverageReport.Status.FINANCIAL_READY;
    }

    private static FinancialCoverageReport.Asset asset(FinancialCoverageMapper.Row row) {
        return new FinancialCoverageReport.Asset(row.chainId(), row.contractAddress(), row.ticker(), row.tokenName(),
                classify(row.securityStatus(), row.fundQualityStatus(), row.securityType(), row.verifiedMetricCount()),
                row.securityStatus().name(), row.fundQualityStatus().name(), name(row.securityType()),
                row.verifiedMetricCount(), row.latestPeriodEnd() == null ? null : row.latestPeriodEnd().toLocalDate(),
                reason(row.securityType(), row.fundQualityStatus(), row.verifiedMetricCount()));
    }

    private static String reason(SecurityType securityType, SecurityFundIdentity.QualityStatus fundQualityStatus,
            long verifiedMetricCount) {
        if (securityType == SecurityType.ETF && fundQualityStatus == SecurityFundIdentity.QualityStatus.VERIFIED) {
            return "Fund identity is verified; company financial statements are not required for this asset.";
        }
        if (!hasVerifiedMetrics(verifiedMetricCount)) {
            return "No confirmed SEC Company Facts observation is stored for this asset.";
        }
        return "Confirmed SEC Company Facts observations are available.";
    }

    private static boolean hasVerifiedMetrics(long verifiedMetricCount) {
        return verifiedMetricCount >= MIN_VERIFIED_METRIC_COUNT;
    }

    private static String name(SecurityType securityType) {
        return securityType == null ? null : securityType.name();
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
