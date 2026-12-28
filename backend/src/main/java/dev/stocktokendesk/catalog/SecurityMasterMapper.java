package dev.stocktokendesk.catalog;

import java.sql.Timestamp;
import java.util.List;
import org.apache.ibatis.annotations.Param;

interface SecurityMasterMapper {
    record Row(Integer chainId, String contractAddress, String cik, String legalName, String sourceName,
               String sourceUrl, Timestamp observedAt, SecurityMaster.QualityStatus qualityStatus) {
    }

    List<Row> findAll();

    Row find(@Param("chainId") int chainId, @Param("contractAddress") String contractAddress);

    void upsert(@Param("security") SecurityMaster security);
}
