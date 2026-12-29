package dev.stocktokendesk.market.execution;

import dev.stocktokendesk.chain.EvmAddressFormat;
import dev.stocktokendesk.chain.EvmQuantityFormat;
import dev.stocktokendesk.market.quote.UniswapProtocol;
import dev.stocktokendesk.market.quote.VerifiedRoute;
import java.math.BigInteger;
import java.util.Map;

/** Canonical ABI for the supported exact-input routes. */
final class RouterCall {
    private static final Map<UniswapProtocol, ProtocolSwapCallEncoder> ENCODERS = Map.of(
            UniswapProtocol.V3, new V3SwapCallEncoder(),
            UniswapProtocol.V4, new V4SwapCallEncoder());
    private RouterCall() {
    }

    record Transaction(String from, String to, String value, String data, String chainId) {
    }

    static String spender(UniswapProtocol protocol) {
        return encoder(protocol).spender();
    }

    static Transaction swap(int signingChain, VerifiedRoute route, boolean buy, String account, String raw,
            String minimum, long deadline) {
        ProtocolSwapCallEncoder encoder = encoder(route.protocol());
        String data = encoder.encode(route, buy, account, new BigInteger(raw), new BigInteger(minimum), deadline);
        return new Transaction(account, encoder.router(), EvmQuantityFormat.ZERO_QUANTITY, EvmAddressFormat.PREFIX + data,
                EvmQuantityFormat.encode(signingChain));
    }

    private static ProtocolSwapCallEncoder encoder(UniswapProtocol protocol) {
        ProtocolSwapCallEncoder encoder = ENCODERS.get(protocol);
        if (encoder == null) throw new IllegalArgumentException(ExecutionFailureMessages.unsupportedSwapProtocol());
        return encoder;
    }
}
