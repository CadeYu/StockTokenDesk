package dev.stocktokendesk.catalog;

import java.sql.Timestamp;
import java.util.List;
import org.apache.ibatis.annotations.Param;

interface SecurityMasterReviewMapper {
    record QueueRow(
            int chainId,
            String contractAddress,
            String ticker,
            String tokenName,
            CompanyProfileCandidate.CandidateStatus candidateStatus,
            String candidateCik,
            String candidateLegalName,
            String fundRegistrantCik,
            String fundSeriesId,
            String fundClassId,
            SecurityFundIdentity.QualityStatus fundQualityStatus,
            SecurityType securityType,
            String cik,
            String legalName,
            String displayName,
            String exchange,
            String sector,
            String industry,
            String website,
            String sourceSetJson,
            SecurityMasterReview.ReviewStatus reviewStatus,
            String reviewer,
            String reason,
            Timestamp reviewedAt,
            Timestamp updatedAt) {
    }

    record EventRow(
            long eventId,
            int chainId,
            String contractAddress,
            SecurityMasterReview.ReviewStatus previousStatus,
            SecurityMasterReview.ReviewStatus nextStatus,
            String reviewer,
            String reason,
            Timestamp occurredAt) {
    }

    List<QueueRow> queue();

    QueueRow find(@Param("chainId") int chainId, @Param("contractAddress") String contractAddress);

    void upsertCurrent(@Param("review") ReviewWrite review);

    int insertEvent(@Param("chainId") int chainId, @Param("contractAddress") String contractAddress,
                    @Param("previousStatus") String previousStatus, @Param("nextStatus") String nextStatus,
                    @Param("reviewer") String reviewer, @Param("reason") String reason,
                    @Param("occurredAt") Timestamp occurredAt);

    List<EventRow> queueEvents();

    List<EventRow> events(@Param("chainId") int chainId, @Param("contractAddress") String contractAddress);

    record ReviewWrite(
            int chainId,
            String contractAddress,
            String ticker,
            String tokenName,
            String candidateStatus,
            String candidateCik,
            String candidateLegalName,
            String securityType,
            String cik,
            String legalName,
            String displayName,
            String exchange,
            String sector,
            String industry,
            String website,
            String sourceSetJson,
            String reviewStatus,
            String reviewer,
            String reason,
            Timestamp reviewedAt) {
    }
}
