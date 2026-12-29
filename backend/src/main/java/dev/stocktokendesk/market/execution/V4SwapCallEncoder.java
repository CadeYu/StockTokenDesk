package dev.stocktokendesk.market.execution;

import static dev.stocktokendesk.market.execution.RouterAbi.address;
import static dev.stocktokendesk.market.execution.RouterAbi.byteArray;
import static dev.stocktokendesk.market.execution.RouterAbi.bytes;
import static dev.stocktokendesk.market.execution.RouterAbi.dynamicTuple;
import static dev.stocktokendesk.market.execution.RouterAbi.fixed;
import static dev.stocktokendesk.market.execution.RouterAbi.tuple;
import static dev.stocktokendesk.market.execution.RouterAbi.word;

import dev.stocktokendesk.chain.AbiIntegerLimits;
import dev.stocktokendesk.market.quote.UniswapProtocol;
import dev.stocktokendesk.market.quote.VerifiedRoute;
import java.math.BigInteger;

final class V4SwapCallEncoder implements ProtocolSwapCallEncoder {
    private static final RouterAbi NO_MINIMUM_HOP_PRICE = word(BigInteger.ZERO);
    private static final RouterAbi EMPTY_HOOK_DATA = bytes("");
    private static final String EXECUTE_WITH_DEADLINE_SELECTOR = "3593564c";
    private static final String SWAP_SETTLE_ALL_TAKE_ALL_ACTIONS = "060c0f";
    private static final String SWAP_COMMAND = "10";

    @Override
    public String router() {
        return UniswapProtocol.V4.routerAddress();
    }

    @Override
    public String spender() {
        return UniswapProtocol.PERMIT2_ADDRESS;
    }

    @Override
    public String encode(VerifiedRoute route, boolean buy, String account, BigInteger amount, BigInteger minimum,
            long deadline) {
        if (minimum.bitLength() > AbiIntegerLimits.UINT128_BITS) {
            throw new IllegalArgumentException("Minimum output exceeds uint128");
        }
        String input = route.input(buy).address();
        String output = route.output(buy).address();
        String swap = tuple(dynamicTuple(fixed(route.encodedKey()), RouterAbi.flag(route.zeroForOne(buy)),
                word(amount), word(minimum), NO_MINIMUM_HOP_PRICE, EMPTY_HOOK_DATA));
        String settle = tuple(address(input), word(amount));
        String take = tuple(address(output), word(minimum));
        String actions = tuple(bytes(SWAP_SETTLE_ALL_TAKE_ALL_ACTIONS), byteArray(swap, settle, take));
        return EXECUTE_WITH_DEADLINE_SELECTOR + tuple(bytes(SWAP_COMMAND), byteArray(actions), word(deadline));
    }
}
