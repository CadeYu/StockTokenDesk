package dev.stocktokendesk.market.quote;

import dev.stocktokendesk.market.rpc.MarketRpcFields;
import dev.stocktokendesk.market.rpc.MarketRpcFormats;
import dev.stocktokendesk.market.rpc.MarketRpcMethods;

import dev.stocktokendesk.api.ApiErrorCode;
import com.fasterxml.jackson.databind.node.ObjectNode;

import dev.stocktokendesk.market.rpc.MarketRpc;

import com.fasterxml.jackson.databind.JsonNode;
import java.io.IOException;
import java.math.BigInteger;
import java.net.URI;

import static dev.stocktokendesk.market.rpc.MarketRpc.JSON;
import static dev.stocktokendesk.market.rpc.MarketRpc.require;

public final class V4Quoter {
    private static final int HEX_PREFIX_LENGTH = 2;
    private static final int ABI_WORD_HEX_LENGTH = 64;
    private static final int ABI_ADDRESS_PADDING_HEX_LENGTH = 24;
    private static final int QUOTE_PARAMS_OFFSET_BYTES = 32;
    private static final int EMPTY_HOOK_DATA_OFFSET_BYTES = 256;
    private static final int ERROR_DATA_OFFSET_BYTES = 36;
    private static final int ERROR_PADDING_BYTES = 28;
    private static final int QUOTE_RESPONSE_WORDS = 2;
    private static final int AMOUNT_OUT_WORD_INDEX = 0;
    private static final int ZERO_FOR_ONE_FALSE = 0;
    private static final int ZERO_FOR_ONE_TRUE = 1;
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
        private QuoteUnavailable() { super(ApiErrorCode.INSUFFICIENT_LIQUIDITY.value()); }
        public String reason() { return getMessage(); }
    }

    public Observation quote(boolean buy, BigInteger amount) throws IOException {
        return quote(VerifiedRoutes.REGISTRY.forPool(dev.stocktokendesk.RobinhoodChain.MAINNET_ID, UniswapProtocol.V4, POOL_ID), buy, amount);
    }

    Observation quote(VerifiedRoute route, boolean buy, BigInteger amount) throws IOException {
        if (amount == null || amount.signum() <= 0 || amount.bitLength() > MAX_INPUT_BITS) {
            throw new IllegalArgumentException("amount must be a positive uint128");
        }
        QuoteBlock head = QuoteBlock.latest(rpc);
        ObjectNode pin = head.pin();
        try {
            require(("0x" + addressWord(POOL_MANAGER)).equalsIgnoreCase(call(POOL_MANAGER_SELECTOR, pin)), "unexpected v4 pool manager");
        } catch (IOException failure) {
            throw new SourceFailure("pool_manager", failure);
        }

        // The dynamic tuple starts at byte 32; its empty hookData starts at tuple byte 256.
        String data = QUOTE_EXACT_INPUT_SINGLE_SELECTOR + word(QUOTE_PARAMS_OFFSET_BYTES) + route.encodedKey()
                + word(route.zeroForOne(buy) ? ZERO_FOR_ONE_TRUE : ZERO_FOR_ONE_FALSE) + word(amount)
                + word(EMPTY_HOOK_DATA_OFFSET_BYTES) + word(0);
        String result;
        try {
            result = call(data, pin);
        } catch (MarketRpc.ExecutionReverted e) {
            String error = INSUFFICIENT_LIQUIDITY_SELECTOR + route.poolId().substring(2);
            String wrapped = QUOTE_CALL_ERROR_SELECTOR + word(QUOTE_PARAMS_OFFSET_BYTES) + word(ERROR_DATA_OFFSET_BYTES)
                    + error + "00".repeat(ERROR_PADDING_BYTES);
            if (wrapped.equals(e.data()) || ("0x" + error).equals(e.data())) {
                throw new QuoteUnavailable();
            }
            throw e;
        }
        require(MarketRpcFormats.isHexValue(result, HEX_PREFIX_LENGTH + ABI_WORD_HEX_LENGTH * QUOTE_RESPONSE_WORDS),
                "invalid v4 quote tuple");
        BigInteger amountOut = new BigInteger(abiWord(result, AMOUNT_OUT_WORD_INDEX), 16);
        require(amountOut.signum() > 0, "zero v4 quote output");
        return new Observation(head.number(), head.hash(), amountOut);
    }

    private String call(String data, JsonNode block) throws IOException {
        ObjectNode tx = JSON.createObjectNode().put(MarketRpcFields.TRANSACTION_TO, QUOTER).put(MarketRpcFields.DATA, data);
        return rpc.call(MarketRpcMethods.ETH_CALL, JSON.createArrayNode().add(tx).add(block)).textValue();
    }

    private static String addressWord(String address) {
        return "0".repeat(ABI_ADDRESS_PADDING_HEX_LENGTH) + address.substring(HEX_PREFIX_LENGTH);
    }

    private static String abiWord(String response, int index) {
        int start = HEX_PREFIX_LENGTH + index * ABI_WORD_HEX_LENGTH;
        return response.substring(start, start + ABI_WORD_HEX_LENGTH);
    }

    private static String word(int value) {
        return ("%0" + ABI_WORD_HEX_LENGTH + "x").formatted(value);
    }

    private static String word(BigInteger value) {
        return ("%0" + ABI_WORD_HEX_LENGTH + "x").formatted(value);
    }
}
