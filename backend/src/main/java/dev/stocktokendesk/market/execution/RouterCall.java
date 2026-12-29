package dev.stocktokendesk.market.execution;

import dev.stocktokendesk.chain.EvmAddressFormat;
import dev.stocktokendesk.market.quote.UniswapProtocol;
import dev.stocktokendesk.market.quote.VerifiedRoute;
import java.math.BigInteger;
import java.util.Map;

/** Canonical ABI for the supported exact-input routes. */
final class RouterCall {
    private static final Map<UniswapProtocol, ProtocolSwapCallEncoder> ENCODERS = Map.of(
            UniswapProtocol.V3, new V3SwapCallEncoder(),
            UniswapProtocol.V4, new V4SwapCallEncoder());
    static final String PERMIT2 = "0x000000000022d473030f116ddee9f6b43ac78ba3";

    private RouterCall() {
    }

    record Transaction(String from, String to, String value, String data, String chainId) {
    }

    static Transaction swap(int signingChain, VerifiedRoute route, boolean buy, String account, String raw,
            String minimum, long deadline) {
        ProtocolSwapCallEncoder encoder = ENCODERS.get(route.protocol());
        if (encoder == null) throw new IllegalArgumentException("Unsupported swap protocol");
        String data = encoder.encode(route, buy, account, new BigInteger(raw), new BigInteger(minimum), deadline);
        return new Transaction(account, encoder.router(), RouterAbi.nativeValue(), EvmAddressFormat.PREFIX + data,
                EvmAddressFormat.PREFIX + Integer.toHexString(signingChain));
    }
}
