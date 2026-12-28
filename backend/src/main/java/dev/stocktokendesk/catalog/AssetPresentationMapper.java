package dev.stocktokendesk.catalog;

import java.sql.Timestamp;
import org.apache.ibatis.annotations.Param;

interface AssetPresentationMapper {
    record Row(Integer chainId, String contractAddress, String ticker, String companyName, String exchange,
               String sector, String summary, String motif, String logoSrc, String themeJson,
               String filingLabel, Timestamp observedAt, AssetPresentation.QualityStatus qualityStatus, String sourceName,
               String sourceUrl, AssetPresentation.ReviewStatus reviewStatus, Timestamp reviewedAt, String reviewedBy) {
    }

    Row find(@Param("chainId") int chainId, @Param("contractAddress") String contractAddress);

    String findReviewStatus(@Param("chainId") int chainId, @Param("contractAddress") String contractAddress);

    int updateReview(@Param("chainId") int chainId, @Param("contractAddress") String contractAddress,
                     @Param("reviewStatus") String reviewStatus, @Param("reviewedAt") Timestamp reviewedAt,
                     @Param("reviewedBy") String reviewedBy);
}
