package dev.stocktokendesk.catalog;

import java.time.Instant;
import java.util.List;
import org.apache.ibatis.annotations.Param;

interface SecCompanyMapper {
    record Target(String cik, String ticker) {}
    record Row(String cik, String ticker, String exchange, String sic, String industry,
               String website, String reports, Instant observedAt) {}

    List<Target> targets();
    Row find(@Param("cik") String cik, @Param("ticker") String ticker);
    void save(Row row);
}
