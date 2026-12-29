package dev.stocktokendesk.market.quote;

import dev.stocktokendesk.market.rpc.MarketRpcFields;
import dev.stocktokendesk.market.rpc.MarketRpcFormats;
import dev.stocktokendesk.market.rpc.MarketRpcMethods;

import com.fasterxml.jackson.databind.node.ObjectNode;

import dev.stocktokendesk.market.rpc.MarketRpc;

import com.fasterxml.jackson.databind.JsonNode;
import java.io.IOException;
import java.math.BigInteger;
import java.net.URI;

import static dev.stocktokendesk.market.rpc.MarketRpc.JSON;
import static dev.stocktokendesk.market.rpc.MarketRpc.require;

public final class V3Quoter {
    private static final int HEX_PREFIX_LENGTH = 2;
    private static final int ABI_WORD_HEX_LENGTH = 64;
    private static final int ABI_ADDRESS_PADDING_HEX_LENGTH = 24;
    private static final int FACTORY_POOL_RESPONSE_WORDS = 1;
    private static final int QUOTE_RESPONSE_WORDS = 4;
    private static final int AMOUNT_OUT_WORD_INDEX = 0;
    private static final int PRICE_AFTER_WORD_INDEX = 1;
    private static final int INITIALIZED_TICKS_CROSSED_WORD_INDEX = 2;
    private static final int INITIALIZED_TICKS_CROSSED_BITS = Integer.SIZE;
    private static final String GET_POOL_SELECTOR = "0x1698ee82";
    private static final String QUOTE_EXACT_INPUT_SINGLE_SELECTOR = "0xc6a5026a";

    public static final String USDG = "0x5fc5360d0400a0fd4f2af552add042d716f1d168";
    public static final String RBLX = "0xf0c4bf4c582cb3836e98394b1d4e7b7281101be8";
    public static final String QUOTER = "0x33e885ed0ec9bf04ecfb19341582aadcb4c8a9e7";
    public static final String POOL = "0x2ef5945cd5664876b6481fdacfaa2942995a4da8";
    public static final int CHAIN_ID = dev.stocktokendesk.RobinhoodChain.MAINNET_ID;
    public static final int FEE = 10_000;
    private static final String FACTORY = "0x1f7d7550b1b028f7571e69a784071f0205fd2efa";
    private static final BigInteger LOWER_LIMIT = new BigInteger("4295128740");
    private static final BigInteger UPPER_LIMIT = new BigInteger("1461446703485210103287273052203988822378723970341");
    static final int MAX_INPUT_BITS = 255; // v3 core casts the exact input to int256.
    private final MarketRpc rpc;

    public record Observation(long blockNumber, String blockHash, BigInteger amountOut) {}

    public static final class QuoteUnavailable extends IOException {
        final String reason;

        public QuoteUnavailable(String message) { this(message, "unavailable", null); }
        private QuoteUnavailable(String message, String reason, Exception cause) {
            super(message, cause);
            this.reason = reason;
        }
    }

    public V3Quoter(MarketRpc rpc) { this.rpc = rpc; }

    public V3Quoter(URI endpoint) {
        rpc = new MarketRpc(endpoint);
    }

    public Observation quote(boolean buy, BigInteger amountIn) throws IOException {
        return quote(VerifiedRoutes.REGISTRY.forPool(dev.stocktokendesk.RobinhoodChain.MAINNET_ID, UniswapProtocol.V3, POOL), buy, amountIn);
    }

    Observation quote(VerifiedRoute route, boolean buy, BigInteger amountIn) throws IOException {
        if (amountIn == null || amountIn.signum() <= 0 || amountIn.bitLength() > MAX_INPUT_BITS) {
            throw new IllegalArgumentException("amountIn must be a positive int256");
        }
        QuoteBlock head = QuoteBlock.latest(rpc);
        ObjectNode block = head.pin();
        String fee = word(BigInteger.valueOf(route.feePips()));
        try {
            String pool = call(FACTORY, GET_POOL_SELECTOR + addressWord(route.currency0()) + addressWord(route.currency1()) + fee,
                    block, FACTORY_POOL_RESPONSE_WORDS);
            require(pool.equalsIgnoreCase(addressWord(route.poolId())), "unexpected factory pool mapping");
        } catch (IOException failure) {
            throw new SourceFailure("factory", failure);
        }

        String tokenIn = route.input(buy).address();
        String tokenOut = route.output(buy).address();
        String data = QUOTE_EXACT_INPUT_SINGLE_SELECTOR + addressWord(tokenIn) + addressWord(tokenOut) + word(amountIn) + fee + word(BigInteger.ZERO);
        String result;
        try {
            result = call(QUOTER, data, block, QUOTE_RESPONSE_WORDS);
        } catch (MarketRpc.ExecutionReverted e) {
            throw new QuoteUnavailable("QuoterV2 execution reverted", "execution_reverted", e);
        }
        BigInteger amountOut = new BigInteger(abiWord(result, AMOUNT_OUT_WORD_INDEX), 16);
        BigInteger priceAfter = new BigInteger(abiWord(result, PRICE_AFTER_WORD_INDEX), 16);
        require(priceAfter.compareTo(LOWER_LIMIT) >= 0 && priceAfter.compareTo(UPPER_LIMIT) <= 0
                && new BigInteger(abiWord(result, INITIALIZED_TICKS_CROSSED_WORD_INDEX), 16).bitLength()
                        <= INITIALIZED_TICKS_CROSSED_BITS,
                "invalid QuoterV2 tuple");
        // The pool loop can exit with unspent input at its directional price limit.
        // QuoterV2 reports only output and the terminal price, so equality is ambiguous.
        if (priceAfter.equals(route.zeroForOne(buy) ? LOWER_LIMIT : UPPER_LIMIT)) throw new QuoteUnavailable("full input consumption unconfirmed", "partial_input", null);
        if (amountOut.signum() == 0) throw new QuoteUnavailable("zero output", "zero_output", null);
        return new Observation(head.number(), head.hash(), amountOut);
    }

    private String call(String to, String data, JsonNode block, int words) throws IOException {
        ObjectNode transaction = JSON.createObjectNode().put(MarketRpcFields.TRANSACTION_TO, to).put(MarketRpcFields.DATA, data);
        String result = rpc.call(MarketRpcMethods.ETH_CALL, JSON.createArrayNode().add(transaction).add(block)).asText();
        require(result.length() == HEX_PREFIX_LENGTH + ABI_WORD_HEX_LENGTH * words
                && MarketRpcFormats.HEX_VALUE.matcher(result).matches(), "invalid ABI response");
        return result.substring(HEX_PREFIX_LENGTH);
    }

    private static String addressWord(String address) {
        return "0".repeat(ABI_ADDRESS_PADDING_HEX_LENGTH) + address.substring(HEX_PREFIX_LENGTH);
    }

    private static String abiWord(String response, int index) {
        int start = index * ABI_WORD_HEX_LENGTH;
        return response.substring(start, start + ABI_WORD_HEX_LENGTH);
    }

    private static String word(BigInteger value) {
        return ("%0" + ABI_WORD_HEX_LENGTH + "x").formatted(value);
    }
}
