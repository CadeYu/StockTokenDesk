package dev.stocktokendesk.market.index;

import java.io.IOException;

interface PoolSwapLogDecoder {
    PoolSwapEvent decode(RawPoolLog log) throws IOException;
}
