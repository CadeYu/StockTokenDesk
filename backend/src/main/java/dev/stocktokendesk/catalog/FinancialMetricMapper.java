package dev.stocktokendesk.catalog;

import java.sql.Date;
import java.sql.Timestamp;
import java.util.List;
import org.apache.ibatis.annotations.Param;

interface FinancialMetricMapper {
    record Row(Integer chainId, String contractAddress, FinancialMetricObservation.Metric metric, String value, String unit,
               Date periodStart, Date periodEnd, String fiscalPeriod, String source, FinancialMetricObservation.SourceType sourceType,
               String rawFactName, String accessionNumber, String sourceUrl, Timestamp observedAt,
               FinancialMetricObservation.QualityStatus qualityStatus) {
    }

    record UpsertRow(int chainId, String contractAddress, String metric, String value, String unit,
                    Date periodStart, Date periodEnd, String fiscalPeriod, String source, String sourceType,
                    String rawFactName, String accessionNumber, String sourceUrl, Timestamp observedAt,
                    String qualityStatus) {
    }

    List<Row> findAll(@Param("chainId") int chainId, @Param("contractAddress") String contractAddress);

    void upsert(@Param("observation") UpsertRow observation);

    long count(@Param("chainId") int chainId, @Param("contractAddress") String contractAddress);
}
