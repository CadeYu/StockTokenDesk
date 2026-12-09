package dev.stocktokendesk.market.execution;

import dev.stocktokendesk.market.quote.UniswapProtocol;
import dev.stocktokendesk.market.quote.VerifiedRoute;

import java.math.BigInteger;

/** Canonical ABI for the two supported exact-input routes. */
final class RouterCall {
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
            String swap = EXACT_INPUT_SINGLE_SELECTOR + address(input) + address(output) + word(route.feePips()) + address(account) + amount + min + word(0);
            data = MULTICALL_WITH_DEADLINE_SELECTOR + word(deadline) + word(64) + byteArray(swap);
        } else {
            if (new BigInteger(minimum).bitLength() > 128) throw new IllegalArgumentException("Minimum output exceeds uint128");
            String pool = route.encodedKey();
            String swap = word(32) + pool + word(route.zeroForOne(buy) ? 1 : 0) + amount + min + word(0) + word(320) + word(0);
            String actions = word(64) + word(128) + bytes(SWAP_SETTLE_ALL_TAKE_ALL_ACTIONS) + byteArray(swap, address(input) + amount, address(output) + min);
            data = EXECUTE_WITH_DEADLINE_SELECTOR + word(96) + word(160) + word(deadline) + bytes(V4_SWAP_COMMAND) + byteArray(actions);
        }
        return new Transaction(account, v3 ? SWAP_ROUTER : UNIVERSAL_ROUTER, "0x0", "0x" + data,
                "0x" + Integer.toHexString(signingChain));
    }

    private static String byteArray(String... values) {
        StringBuilder offsets = new StringBuilder();
        StringBuilder payload = new StringBuilder();
        for (String value : values) {
            offsets.append(word(values.length * 32L + payload.length() / 2));
            payload.append(bytes(value));
        }
        return word(values.length) + offsets + payload;
    }
    private static String bytes(String hex) { return word(hex.length() / 2) + hex + "0".repeat((64 - hex.length() % 64) % 64); }
    private static String address(String hex) { return word(new BigInteger(hex.substring(2), 16)); }
    private static String word(long value) { return word(BigInteger.valueOf(value)); }
    private static String word(BigInteger value) { return "%064x".formatted(value); }
}
