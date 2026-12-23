package dev.stocktokendesk.catalog;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import java.time.LocalDate;
import java.util.List;
import org.apache.ibatis.annotations.Param;

public interface CatalogMapper extends BaseMapper<CatalogMapper.Header> {
    @TableName("catalog_snapshot")
    final class Header {
        @TableId(type = IdType.AUTO)
        public Long id;
        public LocalDate observedDate;
        public byte[] fingerprint;

        Header(LocalDate observedDate, byte[] fingerprint) {
            this.observedDate = observedDate;
            this.fingerprint = fingerprint;
        }
    }

    record Row(LocalDate observedDate, Integer chainId, String contractAddress, String rhjUid,
               String ticker, String tokenName, String mappingStatus) {}

    Long publishedId(@Param("fingerprint") byte[] fingerprint);
    void insertEntries(@Param("id") long id, @Param("offset") int offset,
                       @Param("tokens") List<RhjSnapshot.Token> tokens);
    List<Row> latest();
    List<Row> directory();
    List<Row> search(@Param("term") String term, @Param("limit") int limit);
    List<Row> token(@Param("chainId") int chainId, @Param("address") String address);
}
