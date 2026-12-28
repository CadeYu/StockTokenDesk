package dev.stocktokendesk.market.index;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.math.BigInteger;
import org.junit.jupiter.api.Test;

class PoolSwapLogDecoderTest {
    private static final String TOKEN = "0x" + "1".repeat(40);
    private static final String V3_POOL = "0x" + "2".repeat(40);
    private static final String V4_POOL = "0x" + "3".repeat(64);
    private static final String TX = "0x" + "4".repeat(64);
    private static final String BLOCK = "0x" + "5".repeat(64);

    @Test
    void decodesV3SettlementAmountWithoutFloatingPointConversion() throws Exception {
        String amount = "9007199254740993";
        RawPoolLog log = raw(PoolProtocol.V3, V3_POOL, UniswapV3SwapLogDecoder.SWAP_TOPIC,
                words("1", amount, "2", "3", "4"), false);

        PoolSwapEvent event = new UniswapV3SwapLogDecoder().decode(log);

        assertEquals(PoolProtocol.V3, event.protocol());
        assertEquals(amount, event.settlementAmountRaw());
        assertEquals("1", event.token0AmountRaw());
        assertEquals(amount, event.token1AmountRaw());
    }

    @Test
    void decodesV4PoolIdAndSettlementToken() throws Exception {
        String amount = "111272399";
        RawPoolLog log = raw(PoolProtocol.V4, V4_POOL, UniswapV4SwapLogDecoder.SWAP_TOPIC,
                words(amount, "2", "3", "4", "5", "6"), true);

        PoolSwapEvent event = new UniswapV4SwapLogDecoder().decode(log);

        assertEquals(V4_POOL, event.poolId());
        assertEquals(amount, event.settlementAmountRaw());
        assertEquals(amount, event.token0AmountRaw());
    }

    private static RawPoolLog raw(PoolProtocol protocol, String poolId, String topic, String data,
            boolean settlementTokenIsToken0) {
        return new RawPoolLog(4663, protocol, poolId, TOKEN, settlementTokenIsToken0, TX, 7, 99, BLOCK, data,
                new String[] {topic, "0x" + "0".repeat(64), "0x" + "0".repeat(64)});
    }

    private static String words(String... values) {
        StringBuilder result = new StringBuilder("0x");
        for (String value : values) {
            result.append(String.format("%064x", new BigInteger(value)));
        }
        return result.toString();
    }
}
