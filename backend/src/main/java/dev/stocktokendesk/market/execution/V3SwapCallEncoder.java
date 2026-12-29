package dev.stocktokendesk.market.execution;

import static dev.stocktokendesk.chain.AbiArgument.address;
import static dev.stocktokendesk.chain.AbiArgument.byteArray;
import static dev.stocktokendesk.chain.AbiArgument.tuple;
import static dev.stocktokendesk.chain.AbiArgument.word;

import dev.stocktokendesk.chain.AbiArgument;
import dev.stocktokendesk.market.quote.UniswapProtocol;
import dev.stocktokendesk.market.quote.VerifiedRoute;
import java.math.BigInteger;

final class V3SwapCallEncoder implements ProtocolSwapCallEncoder {
    private static final AbiArgument NO_PRICE_LIMIT = word(BigInteger.ZERO);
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
        String swap = EXACT_INPUT_SINGLE_SELECTOR + tuple(address(input), address(output), word(route.feePips()),
                address(account), word(amount), word(minimum), NO_PRICE_LIMIT);
        return MULTICALL_WITH_DEADLINE_SELECTOR + tuple(word(deadline), byteArray(swap));
    }
}
