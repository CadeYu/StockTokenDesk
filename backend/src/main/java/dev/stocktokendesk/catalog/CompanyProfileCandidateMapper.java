package dev.stocktokendesk.catalog;

import java.sql.Timestamp;
import java.util.List;
import org.apache.ibatis.annotations.Param;

interface CompanyProfileCandidateMapper {
    record Row(Integer chainId, String contractAddress, String ticker, String tokenName,
               CompanyProfileCandidate.CandidateStatus candidateStatus, String cik, String legalName, String sourceName,
               String sourceUrl, Timestamp observedAt, String reason) {
    }

    void upsert(@Param("candidate") CompanyProfileCandidate candidate);

    List<Row> findAll();
}
