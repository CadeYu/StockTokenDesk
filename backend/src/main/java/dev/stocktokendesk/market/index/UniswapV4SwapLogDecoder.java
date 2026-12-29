package dev.stocktokendesk.market.index;

import java.io.IOException;

public final class UniswapV4SwapLogDecoder implements PoolSwapLogDecoder {
    public static final String SWAP_TOPIC = "0x40e9cecb9f5f1f1c5b9c97dec2917b7ee92e57ba5563708daca94dd84ad7112f";
    public static final int DATA_WORDS = 6;

    @Override
    public PoolSwapEvent decode(RawPoolLog log) throws IOException {
        return SwapLogEncoding.decode(PoolProtocol.V4, log);
    }
}
