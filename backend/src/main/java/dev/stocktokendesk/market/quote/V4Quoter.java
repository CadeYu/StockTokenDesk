package dev.stocktokendesk.market.quote;

import com.fasterxml.jackson.databind.node.ObjectNode;

import dev.stocktokendesk.market.rpc.MarketRpc;

import com.fasterxml.jackson.databind.JsonNode;
import java.io.IOException;
import java.math.BigInteger;
import java.net.URI;

import static dev.stocktokendesk.market.rpc.MarketRpc.JSON;
import static dev.stocktokendesk.market.rpc.MarketRpc.require;

public final class V4Quoter {
    private static final String POOL_MANAGER_SELECTOR = "0xdc4c90d3";
    private static final String QUOTE_EXACT_INPUT_SINGLE_SELECTOR = "0xaa9d21cb";
    private static final String INSUFFICIENT_LIQUIDITY_SELECTOR = "7a5ed734";
    private static final String QUOTE_CALL_ERROR_SELECTOR = "0x6190b2b0";

    public static final String POOL_ID = "0x8e0915e4860ad0426dd2f740f44cf6f4f675ae8c9f6a0ad42e323aba809a6149";
    public static final String POOL_MANAGER = "0x8366a39cc670b4001a1121b8f6a443a643e40951";
    public static final String QUOTER = "0x8dc178efb8111bb0973dd9d722ebeff267c98f94";
    public static final int FEE = 10_000;
    public static final int TICK_SPACING = 100;
    public static final String HOOKS = "0x0000000000000000000000000000000000000000";

    static final int MAX_INPUT_BITS = 128; // IV4Quoter.QuoteExactSingleParams.exactAmount is uint128.
    private final MarketRpc rpc;

    public V4Quoter(MarketRpc rpc) { this.rpc = rpc; }

    public V4Quoter(URI endpoint) { rpc = new MarketRpc(endpoint); }

    public record Observation(long blockNumber, String blockHash, BigInteger amountOut) {}

    public static final class QuoteUnavailable extends IOException {
        private QuoteUnavailable() { super("INSUFFICIENT_LIQUIDITY"); }
        public String reason() { return getMessage(); }
    }

    public Observation quote(boolean buy, BigInteger amount) throws IOException {
        return quote(VerifiedRoutes.REGISTRY.forPool(dev.stocktokendesk.RobinhoodChain.MAINNET_ID, UniswapProtocol.V4, POOL_ID), buy, amount);
    }

    Observation quote(VerifiedRoute route, boolean buy, BigInteger amount) throws IOException {
        if (amount == null || amount.signum() <= 0 || amount.bitLength() > MAX_INPUT_BITS) {
            throw new IllegalArgumentException("amount must be a positive uint128");
        }
        rpc.verifyChain();
        JsonNode head = rpc.call("eth_getBlockByNumber", JSON.createArrayNode().add("latest").add(false));
        long number = MarketRpc.quantity(head, "number", 63);
        String hash = MarketRpc.hash(head, "hash");
        ObjectNode pin = JSON.createObjectNode().put("blockHash", hash).put("requireCanonical", true);
        require(("0x" + addressWord(POOL_MANAGER)).equalsIgnoreCase(call(POOL_MANAGER_SELECTOR, pin)), "unexpected v4 pool manager");

        // The dynamic tuple starts at byte 32; its empty hookData starts at tuple byte 256.
        String data = QUOTE_EXACT_INPUT_SINGLE_SELECTOR + word(32) + route.encodedKey() + word(route.zeroForOne(buy) ? 1 : 0) + "%064x".formatted(amount)
                + word(256) + word(0);
        String result;
        try {
            result = call(data, pin);
        } catch (MarketRpc.ExecutionReverted e) {
            String error = INSUFFICIENT_LIQUIDITY_SELECTOR + route.poolId().substring(2);
            String wrapped = QUOTE_CALL_ERROR_SELECTOR + word(32) + word(36) + error + "00".repeat(28);
            if (wrapped.equals(e.data()) || ("0x" + error).equals(e.data())) {
                throw new QuoteUnavailable();
            }
            throw e;
        }
        require(result != null && result.matches("0x[0-9a-fA-F]{128}"), "invalid v4 quote tuple");
        BigInteger amountOut = new BigInteger(result.substring(2, 66), 16);
        require(amountOut.signum() > 0, "zero v4 quote output");
        return new Observation(number, hash, amountOut);
    }

    private String call(String data, JsonNode block) throws IOException {
        ObjectNode tx = JSON.createObjectNode().put("to", QUOTER).put("data", data);
        return rpc.call("eth_call", JSON.createArrayNode().add(tx).add(block)).textValue();
    }

    private static String addressWord(String address) { return "0".repeat(24) + address.substring(2); }
    private static String word(int value) { return "%064x".formatted(value); }
}
