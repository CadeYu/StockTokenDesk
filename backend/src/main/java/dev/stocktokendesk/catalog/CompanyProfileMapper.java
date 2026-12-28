package dev.stocktokendesk.catalog;

import java.sql.Timestamp;
import org.apache.ibatis.annotations.Param;

interface CompanyProfileMapper {
    record Row(Integer chainId, String contractAddress, String displayName, String legalName, String ticker,
               String exchange, String sector, String industry, String website, String source, String sourceUrl,
               Timestamp observedAt, CompanyProfileObservation.QualityStatus qualityStatus) {
    }

    Row find(@Param("chainId") int chainId, @Param("contractAddress") String contractAddress);

    void upsert(@Param("profile") CompanyProfileObservation profile);
}
