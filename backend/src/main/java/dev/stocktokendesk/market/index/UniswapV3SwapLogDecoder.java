package dev.stocktokendesk.market.index;

import java.io.IOException;

public final class UniswapV3SwapLogDecoder implements PoolSwapLogDecoder {
    public static final String SWAP_TOPIC = "0xc42079f94a6350d7e6235f29174924f928cc2ac818eb64fed8004e115fbcca67";
    public static final int DATA_WORDS = 5;

    @Override
    public PoolSwapEvent decode(RawPoolLog log) throws IOException {
        return SwapLogEncoding.decode(PoolProtocol.V3, log);
    }
}
