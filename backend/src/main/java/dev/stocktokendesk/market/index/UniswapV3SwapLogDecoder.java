package dev.stocktokendesk.market.index;

import java.io.IOException;
import java.math.BigInteger;
import java.nio.ByteBuffer;

public final class UniswapV3SwapLogDecoder implements PoolSwapLogDecoder {
    public static final String SWAP_TOPIC = "0xc42079f94a6350d7e6235f29174924f928cc2ac818eb64fed8004e115fbcca67";
    private static final int WORDS = 5;
    private static final int TOPIC_COUNT = 3;
    private static final int EVENT_TOPIC_POSITION = 0;

    public PoolSwapEvent decode(RawPoolLog log) throws IOException {
        if (log.protocol() != PoolProtocol.V3 || log.topics().length != TOPIC_COUNT
                || !SWAP_TOPIC.equalsIgnoreCase(log.topics()[EVENT_TOPIC_POSITION])) {
            throw new IOException("Unexpected Uniswap V3 Swap log");
        }
        byte[] payload = SwapLogEncoding.decodePayload(log.data(), WORDS);
        ByteBuffer buffer = ByteBuffer.wrap(payload);
        BigInteger amount0 = new BigInteger(SwapLogEncoding.nextWord(buffer));
        BigInteger amount1 = new BigInteger(SwapLogEncoding.nextWord(buffer));
        SwapLogEncoding.nextWord(buffer);
        SwapLogEncoding.nextWord(buffer);
        SwapLogEncoding.nextWord(buffer);
        String settlement = SwapLogEncoding.absolute(log.settlementTokenIsToken0() ? amount0 : amount1);
        return new PoolSwapEvent(log.chainId(), log.protocol(), log.poolId(), log.tokenAddress(),
                log.transactionHash(), log.logIndex(), log.blockNumber(), log.blockHash(), null, settlement,
                amount0.toString(), amount1.toString());
    }
}
