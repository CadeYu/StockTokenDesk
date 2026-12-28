package dev.stocktokendesk.market.index;

import java.io.IOException;
import java.math.BigInteger;
import java.nio.ByteBuffer;
import java.util.HexFormat;

public final class UniswapV3SwapLogDecoder {
    public static final String SWAP_TOPIC = "0xc42079f94a6350d7e6235f29174924f928cc2ac818eb64fed8004e115fbcca67";
    private static final int WORD_BYTES = 32;
    private static final int WORDS = 5;

    public PoolSwapEvent decode(RawPoolLog log) throws IOException {
        if (log.protocol() != PoolProtocol.V3 || log.topics().length != 3
                || !SWAP_TOPIC.equalsIgnoreCase(log.topics()[0])) {
            throw new IOException("Unexpected Uniswap V3 Swap log");
        }
        byte[] payload = decodePayload(log.data(), WORDS);
        ByteBuffer buffer = ByteBuffer.wrap(payload);
        BigInteger amount0 = new BigInteger(nextWord(buffer));
        BigInteger amount1 = new BigInteger(nextWord(buffer));
        nextWord(buffer);
        nextWord(buffer);
        nextWord(buffer);
        String settlement = absolute(log.settlementTokenIsToken0() ? amount0 : amount1);
        return new PoolSwapEvent(log.chainId(), log.protocol(), log.poolId(), log.tokenAddress(),
                log.transactionHash(), log.logIndex(), log.blockNumber(), log.blockHash(), null, settlement,
                amount0.toString(), amount1.toString());
    }

    static byte[] decodePayload(String data, int words) throws IOException {
        if (data == null || !data.matches("0x[0-9a-fA-F]+")
                || data.length() != 2 + words * WORD_BYTES * 2) {
            throw new IOException("Invalid Swap data length");
        }
        try {
            return HexFormat.of().parseHex(data, 2, data.length());
        } catch (IllegalArgumentException invalidHex) {
            throw new IOException("Invalid Swap data encoding", invalidHex);
        }
    }

    static byte[] nextWord(ByteBuffer buffer) {
        byte[] word = new byte[WORD_BYTES];
        buffer.get(word);
        return word;
    }

    static String absolute(BigInteger amount) {
        return amount.abs().toString();
    }
}
