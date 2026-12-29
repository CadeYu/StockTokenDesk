package dev.stocktokendesk.market.index;

import dev.stocktokendesk.market.quote.UniswapProtocol;
import java.io.IOException;
import java.util.Map;

final class PoolLogRegistry {
    private static final Map<PoolProtocol, Definition> DEFINITIONS = Map.of(
            PoolProtocol.V3, new Definition(new UniswapV3SwapLogDecoder(),
                    new PoolLogFormat(UniswapV3SwapLogDecoder.SWAP_TOPIC,
                            PoolLogFormat.AddressMode.POOL, PoolLogFormat.PoolTopicMode.NONE, null)),
            PoolProtocol.V4, new Definition(new UniswapV4SwapLogDecoder(),
                    new PoolLogFormat(UniswapV4SwapLogDecoder.SWAP_TOPIC,
                            PoolLogFormat.AddressMode.POOL_MANAGER, PoolLogFormat.PoolTopicMode.POOL_ID,
                            UniswapProtocol.V4.poolManagerAddress())));

    private PoolLogRegistry() {
    }

    static PoolLogFormat format(PoolProtocol protocol) throws IOException {
        return definition(protocol).format();
    }

    static PoolSwapLogDecoder decoder(PoolProtocol protocol) throws IOException {
        return definition(protocol).decoder();
    }

    private static Definition definition(PoolProtocol protocol) throws IOException {
        Definition definition = DEFINITIONS.get(protocol);
        if (definition == null) {
            throw new IOException("Unsupported pool protocol: " + protocol);
        }
        return definition;
    }

    private record Definition(PoolSwapLogDecoder decoder, PoolLogFormat format) {
    }
}
