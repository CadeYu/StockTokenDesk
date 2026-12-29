package dev.stocktokendesk.market.execution;

import static dev.stocktokendesk.chain.AbiArgument.address;
import static dev.stocktokendesk.chain.AbiArgument.byteArray;
import static dev.stocktokendesk.chain.AbiArgument.bytes;
import static dev.stocktokendesk.chain.AbiArgument.dynamicTuple;
import static dev.stocktokendesk.chain.AbiArgument.fixed;
import static dev.stocktokendesk.chain.AbiArgument.tuple;
import static dev.stocktokendesk.chain.AbiArgument.word;

import dev.stocktokendesk.chain.AbiArgument;
import dev.stocktokendesk.chain.AbiIntegerLimits;
import dev.stocktokendesk.market.quote.UniswapProtocol;
import dev.stocktokendesk.market.quote.VerifiedRoute;
import java.math.BigInteger;

final class V4SwapCallEncoder implements ProtocolSwapCallEncoder {
    private static final AbiArgument NO_MINIMUM_HOP_PRICE = word(BigInteger.ZERO);
    private static final AbiArgument EMPTY_HOOK_DATA = bytes("");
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
            throw new IllegalArgumentException(ExecutionFailureMessages.minimumOutputExceedsUint128());
        }
        String input = route.input(buy).address();
        String output = route.output(buy).address();
        String swap = tuple(dynamicTuple(fixed(route.encodedKey()), AbiArgument.flag(route.zeroForOne(buy)),
                word(amount), word(minimum), NO_MINIMUM_HOP_PRICE, EMPTY_HOOK_DATA));
        String settle = tuple(address(input), word(amount));
        String take = tuple(address(output), word(minimum));
        String actions = tuple(bytes(SWAP_SETTLE_ALL_TAKE_ALL_ACTIONS), byteArray(swap, settle, take));
        return EXECUTE_WITH_DEADLINE_SELECTOR + tuple(bytes(SWAP_COMMAND), byteArray(actions), word(deadline));
    }
}
