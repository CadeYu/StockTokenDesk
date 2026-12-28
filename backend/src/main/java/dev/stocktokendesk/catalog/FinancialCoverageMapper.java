package dev.stocktokendesk.catalog;

import java.sql.Date;
import java.util.List;

interface FinancialCoverageMapper {
    record Row(int chainId, String contractAddress, String ticker, String tokenName,
            SecurityMaster.QualityStatus securityStatus, SecurityFundIdentity.QualityStatus fundQualityStatus,
            SecurityType securityType, long verifiedMetricCount, Date latestPeriodEnd) {
    }

    List<Row> findLatest();
}
