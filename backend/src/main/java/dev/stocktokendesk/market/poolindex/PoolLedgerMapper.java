package dev.stocktokendesk.market.poolindex;

import dev.stocktokendesk.market.poolindex.PoolChain.Header;
import dev.stocktokendesk.market.poolindex.PoolLedger.CanonicalSwap;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.cursor.Cursor;

public interface PoolLedgerMapper {
    record BlockSwapRow(long height, String blockHash, String transactionHash, Integer logIndex,
                        String rawLog, String amount0, String amount1) {}

    String lockName(@Param("pool") IndexedPool pool);
    Integer acquireLock(@Param("name") String name);
    Integer releaseLock(@Param("name") String name);
    Header tip(@Param("pool") IndexedPool pool);
    Header at(@Param("pool") IndexedPool pool, @Param("height") long height);
    void insertBlock(@Param("pool") IndexedPool pool, @Param("block") Header block);
    void insertSwap(@Param("pool") IndexedPool pool, @Param("swap") CanonicalSwap swap);
    void rewind(@Param("pool") IndexedPool pool, @Param("height") long height);
    void setReorgPending(@Param("pool") IndexedPool pool, @Param("pending") boolean pending);
    Boolean reorgPending(@Param("pool") IndexedPool pool);
    Cursor<BlockSwapRow> reportRows(@Param("pool") IndexedPool pool, @Param("from") long from, @Param("to") long to);
}
