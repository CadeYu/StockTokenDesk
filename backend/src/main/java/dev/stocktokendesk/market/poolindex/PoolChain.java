package dev.stocktokendesk.market.poolindex;

import java.io.IOException;
import java.math.BigInteger;
import java.util.List;

public interface PoolChain {
    record Header(long height, String hash, String parentHash, Long timestamp) {}
    record Swap(String transactionHash, int logIndex, String rawLog, BigInteger amount0, BigInteger amount1) {}

    Header header(long height) throws IOException;
    List<Swap> swaps(Header block) throws IOException;
}
