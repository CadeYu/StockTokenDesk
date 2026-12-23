package dev.stocktokendesk.catalog;

import java.sql.Timestamp;
import java.util.List;
import org.apache.ibatis.annotations.Param;

interface AssetPresentationReviewMapper {
    record QueueRow(int chainId, String contractAddress, String ticker, String companyName,
                    String reviewStatus, String sourceName, String sourceUrl, Timestamp reviewedAt,
                    String reviewedBy, Timestamp updatedAt) {
    }

    record EventRow(long eventId, int chainId, String contractAddress, String previousStatus,
                    String nextStatus, String reviewer, String reason, Timestamp occurredAt) {
    }

    List<QueueRow> queue();

    List<EventRow> events(@Param("chainId") int chainId, @Param("contractAddress") String contractAddress);

    String currentStatus(@Param("chainId") int chainId, @Param("contractAddress") String contractAddress);

    int updateCurrent(@Param("chainId") int chainId, @Param("contractAddress") String contractAddress,
                      @Param("reviewStatus") String reviewStatus, @Param("reviewedAt") Timestamp reviewedAt,
                      @Param("reviewedBy") String reviewedBy);

    int insertEvent(@Param("chainId") int chainId, @Param("contractAddress") String contractAddress,
                    @Param("previousStatus") String previousStatus, @Param("nextStatus") String nextStatus,
                    @Param("reviewer") String reviewer, @Param("reason") String reason,
                    @Param("occurredAt") Timestamp occurredAt);
}
