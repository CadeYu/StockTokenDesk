package dev.stocktokendesk.market.execution;

import dev.stocktokendesk.chain.AbiIntegerLimits;
import dev.stocktokendesk.market.quote.UniswapProtocol;
import dev.stocktokendesk.market.quote.VerifiedRoute;
import java.math.BigInteger;

final class V4SwapCallEncoder implements ProtocolSwapCallEncoder {
    private static final int POOL_KEY_OFFSET_BYTES = 32;
    private static final int HOOK_DATA_OFFSET_BYTES = 320;
    private static final int ACTION_INPUTS_OFFSET_BYTES = 64;
    private static final int ACTIONS_ARRAY_OFFSET_BYTES = 128;
    private static final int COMMANDS_OFFSET_BYTES = 96;
    private static final int INPUTS_OFFSET_BYTES = 160;
    private static final int ZERO_VALUE = 0;
    private static final int ZERO_FOR_ONE_FALSE = 0;
    private static final int ZERO_FOR_ONE_TRUE = 1;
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
        String swap = RouterAbi.word(POOL_KEY_OFFSET_BYTES) + route.encodedKey()
                + RouterAbi.word(route.zeroForOne(buy) ? ZERO_FOR_ONE_TRUE : ZERO_FOR_ONE_FALSE)
                + RouterAbi.word(amount) + RouterAbi.word(minimum) + RouterAbi.word(ZERO_VALUE)
                + RouterAbi.word(HOOK_DATA_OFFSET_BYTES) + RouterAbi.word(ZERO_VALUE);
        String actions = RouterAbi.word(ACTION_INPUTS_OFFSET_BYTES) + RouterAbi.word(ACTIONS_ARRAY_OFFSET_BYTES)
                + RouterAbi.bytes(SWAP_SETTLE_ALL_TAKE_ALL_ACTIONS)
                + RouterAbi.byteArray(swap, RouterAbi.address(input) + RouterAbi.word(amount),
                        RouterAbi.address(output) + RouterAbi.word(minimum));
        return EXECUTE_WITH_DEADLINE_SELECTOR + RouterAbi.word(COMMANDS_OFFSET_BYTES)
                + RouterAbi.word(INPUTS_OFFSET_BYTES) + RouterAbi.word(deadline)
                + RouterAbi.bytes(SWAP_COMMAND) + RouterAbi.byteArray(actions);
    }
}
