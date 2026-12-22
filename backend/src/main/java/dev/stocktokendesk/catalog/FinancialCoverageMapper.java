package dev.stocktokendesk.catalog;

import java.sql.Date;
import java.util.List;

interface FinancialCoverageMapper {
    record Row(int chainId, String contractAddress, String ticker, String tokenName,
               String securityStatus, String fundQualityStatus, long verifiedMetricCount,
               Date latestPeriodEnd) {
    }

    List<Row> findLatest();
}
