package dev.stocktokendesk.market.execution;

import dev.stocktokendesk.chain.AbiIntegerLimits;
import dev.stocktokendesk.chain.EvmAddressFormat;
import dev.stocktokendesk.chain.AbiHexFormat;
import dev.stocktokendesk.market.quote.UniswapProtocol;
import dev.stocktokendesk.market.quote.VerifiedRoute;

import java.math.BigInteger;

/** Canonical ABI for the two supported exact-input routes. */
final class RouterCall {
    private static final int V3_BYTE_ARRAY_OFFSET_BYTES = 64;
    private static final int V4_POOL_KEY_OFFSET_BYTES = 32;
    private static final int V4_HOOK_DATA_OFFSET_BYTES = 320;
    private static final int V4_ACTION_INPUTS_OFFSET_BYTES = 64;
    private static final int V4_ACTIONS_ARRAY_OFFSET_BYTES = 128;
    private static final int V4_COMMANDS_OFFSET_BYTES = 96;
    private static final int V4_INPUTS_OFFSET_BYTES = 160;
    private static final int ZERO_VALUE = 0;
    private static final int ZERO_FOR_ONE_FALSE = 0;
    private static final int ZERO_FOR_ONE_TRUE = 1;
    private static final String NATIVE_TRANSACTION_VALUE = EvmAddressFormat.PREFIX + "0";
    private static final String EXACT_INPUT_SINGLE_SELECTOR = "04e45aaf";
    private static final String MULTICALL_WITH_DEADLINE_SELECTOR = "5ae401dc";
    private static final String EXECUTE_WITH_DEADLINE_SELECTOR = "3593564c";
    private static final String SWAP_SETTLE_ALL_TAKE_ALL_ACTIONS = "060c0f";
    private static final String V4_SWAP_COMMAND = "10";

    static final String PERMIT2 = "0x000000000022d473030f116ddee9f6b43ac78ba3";
    private static final String SWAP_ROUTER = "0xcaf681a66d020601342297493863e78c959e5cb2";
    private static final String UNIVERSAL_ROUTER = "0x204faca1764b154221e35c0d20abb3c525710498";
    record Transaction(String from, String to, String value, String data, String chainId) {}

    static Transaction swap(int signingChain, VerifiedRoute route, boolean buy, String account, String raw, String minimum, long deadline) {
        boolean v3 = route.protocol() == UniswapProtocol.V3;
        String input = route.input(buy).address(), output = route.output(buy).address();
        String amount = word(new BigInteger(raw)), min = word(new BigInteger(minimum));
        String data;
        if (v3) {
            String swap = EXACT_INPUT_SINGLE_SELECTOR + address(input) + address(output) + word(route.feePips())
                    + address(account) + amount + min + word(ZERO_VALUE);
            data = MULTICALL_WITH_DEADLINE_SELECTOR + word(deadline) + word(V3_BYTE_ARRAY_OFFSET_BYTES)
                    + byteArray(swap);
        } else {
            if (new BigInteger(minimum).bitLength() > AbiIntegerLimits.UINT128_BITS) throw new IllegalArgumentException("Minimum output exceeds uint128");
            String pool = route.encodedKey();
            String swap = word(V4_POOL_KEY_OFFSET_BYTES) + pool
                    + word(route.zeroForOne(buy) ? ZERO_FOR_ONE_TRUE : ZERO_FOR_ONE_FALSE) + amount + min
                    + word(ZERO_VALUE) + word(V4_HOOK_DATA_OFFSET_BYTES) + word(ZERO_VALUE);
            String actions = word(V4_ACTION_INPUTS_OFFSET_BYTES) + word(V4_ACTIONS_ARRAY_OFFSET_BYTES)
                    + bytes(SWAP_SETTLE_ALL_TAKE_ALL_ACTIONS)
                    + byteArray(swap, address(input) + amount, address(output) + min);
            data = EXECUTE_WITH_DEADLINE_SELECTOR + word(V4_COMMANDS_OFFSET_BYTES) + word(V4_INPUTS_OFFSET_BYTES)
                    + word(deadline) + bytes(V4_SWAP_COMMAND) + byteArray(actions);
        }
        return new Transaction(account, v3 ? SWAP_ROUTER : UNIVERSAL_ROUTER, NATIVE_TRANSACTION_VALUE, EvmAddressFormat.PREFIX + data,
                EvmAddressFormat.PREFIX + Integer.toHexString(signingChain));
    }

    private static String byteArray(String... values) {
        StringBuilder offsets = new StringBuilder();
        StringBuilder payload = new StringBuilder();
        for (String value : values) {
            offsets.append(word(values.length * (long) AbiHexFormat.WORD_BYTES + payload.length() / AbiHexFormat.HEX_PREFIX_LENGTH));
            payload.append(bytes(value));
        }
        return word(values.length) + offsets + payload;
    }
    private static String bytes(String hex) {
        int padding = (AbiHexFormat.WORD_HEX_LENGTH - hex.length() % AbiHexFormat.WORD_HEX_LENGTH) % AbiHexFormat.WORD_HEX_LENGTH;
        return word(hex.length() / AbiHexFormat.HEX_PREFIX_LENGTH) + hex + "0".repeat(padding);
    }
    private static String address(String hex) { return word(new BigInteger(hex.substring(AbiHexFormat.HEX_PREFIX_LENGTH), AbiHexFormat.HEX_RADIX)); }
    private static String word(long value) { return word(BigInteger.valueOf(value)); }
    private static String word(BigInteger value) { return AbiHexFormat.word(value); }
}
