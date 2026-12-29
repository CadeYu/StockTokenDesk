package dev.stocktokendesk.market.index;

import dev.stocktokendesk.chain.AbiHexFormat;
import dev.stocktokendesk.market.rpc.MarketRpcFormats;

import java.io.IOException;
import java.math.BigInteger;
import java.nio.ByteBuffer;
import java.util.HexFormat;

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
        if (!MarketRpcFormats.isHexValue(data, AbiHexFormat.HEX_PREFIX_LENGTH + words * AbiHexFormat.WORD_BYTES * AbiHexFormat.BYTE_HEX_LENGTH)) {
            throw new IOException("Invalid Swap data length");
        }
        try {
            return HexFormat.of().parseHex(data, AbiHexFormat.HEX_PREFIX_LENGTH, data.length());
        } catch (IllegalArgumentException invalidHex) {
            throw new IOException("Invalid Swap data encoding", invalidHex);
        }
    }

    static byte[] nextWord(ByteBuffer buffer) {
        byte[] word = new byte[AbiHexFormat.WORD_BYTES];
        buffer.get(word);
        return word;
    }

    static String absolute(BigInteger amount) {
        return amount.abs().toString();
    }
}
