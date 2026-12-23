package dev.stocktokendesk.catalog;

import java.sql.Timestamp;
import org.apache.ibatis.annotations.Param;

interface FinancialPresentationPolicyMapper {
    record Row(int chainId, String contractAddress, String displayStatus, String title, String reason,
               String source, String sourceUrl, Timestamp observedAt) {
    }

    Row find(@Param("chainId") int chainId, @Param("contractAddress") String contractAddress);
}
