package dev.stocktokendesk.catalog;

import java.sql.Timestamp;
import java.util.List;
import org.apache.ibatis.annotations.Param;

interface SecurityFundIdentityMapper {
    record Row(Integer chainId, String contractAddress, String ticker, String registrantCik,
               String seriesId, String classId, String sourceName, String sourceUrl,
               Timestamp observedAt, SecurityFundIdentity.QualityStatus qualityStatus, String reason) {
    }

    void upsert(@Param("identity") SecurityFundIdentity identity);

    void deleteAll();

    Row findIdentity(@Param("chainId") int chainId, @Param("contractAddress") String contractAddress);

    int setQualityStatus(@Param("chainId") int chainId, @Param("contractAddress") String contractAddress,
                            @Param("qualityStatus") String qualityStatus);

    List<Row> findAll();
}
