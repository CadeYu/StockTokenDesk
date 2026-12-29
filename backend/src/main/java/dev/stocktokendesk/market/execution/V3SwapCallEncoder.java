package dev.stocktokendesk.market.execution;

import dev.stocktokendesk.market.quote.UniswapProtocol;
import dev.stocktokendesk.market.quote.VerifiedRoute;
import java.math.BigInteger;

final class V3SwapCallEncoder implements ProtocolSwapCallEncoder {
    private static final int BYTE_ARRAY_OFFSET_BYTES = 64;
    private static final int ZERO_VALUE = 0;
    private static final String EXACT_INPUT_SINGLE_SELECTOR = "04e45aaf";
    private static final String MULTICALL_WITH_DEADLINE_SELECTOR = "5ae401dc";

    @Override
    public String router() {
        return UniswapProtocol.V3.routerAddress();
    }

    @Override
    public String spender() {
        return router();
    }

    @Override
    public String encode(VerifiedRoute route, boolean buy, String account, BigInteger amount, BigInteger minimum,
            long deadline) {
        String input = route.input(buy).address();
        String output = route.output(buy).address();
        String swap = EXACT_INPUT_SINGLE_SELECTOR + RouterAbi.address(input) + RouterAbi.address(output)
                + RouterAbi.word(route.feePips()) + RouterAbi.address(account) + RouterAbi.word(amount)
                + RouterAbi.word(minimum) + RouterAbi.word(ZERO_VALUE);
        return MULTICALL_WITH_DEADLINE_SELECTOR + RouterAbi.word(deadline)
                + RouterAbi.word(BYTE_ARRAY_OFFSET_BYTES) + RouterAbi.byteArray(swap);
    }
}
