package dev.stocktokendesk.market.index;

import java.io.IOException;
import java.math.BigInteger;
import java.nio.ByteBuffer;

public final class UniswapV4SwapLogDecoder implements PoolSwapLogDecoder {
    public static final String SWAP_TOPIC = "0x40e9cecb9f5f1f1c5b9c97dec2917b7ee92e57ba5563708daca94dd84ad7112f";
    private static final int DATA_WORDS = 6;
    private static final int TOPIC_COUNT = 3;
    private static final int EVENT_TOPIC_POSITION = 0;

    public PoolSwapEvent decode(RawPoolLog log) throws IOException {
        if (log.protocol() != PoolProtocol.V4 || log.topics().length != TOPIC_COUNT
                || !SWAP_TOPIC.equalsIgnoreCase(log.topics()[EVENT_TOPIC_POSITION])) {
            throw new IOException("Unexpected Uniswap V4 Swap log");
        }
        byte[] payload = UniswapV3SwapLogDecoder.decodePayload(log.data(), DATA_WORDS);
        ByteBuffer buffer = ByteBuffer.wrap(payload);
        BigInteger amount0 = new BigInteger(UniswapV3SwapLogDecoder.nextWord(buffer));
        BigInteger amount1 = new BigInteger(UniswapV3SwapLogDecoder.nextWord(buffer));
        String settlement = UniswapV3SwapLogDecoder.absolute(log.settlementTokenIsToken0() ? amount0 : amount1);
        return new PoolSwapEvent(log.chainId(), log.protocol(), log.poolId(), log.tokenAddress(),
                log.transactionHash(), log.logIndex(), log.blockNumber(), log.blockHash(), null, settlement,
                amount0.toString(), amount1.toString());
    }
}
