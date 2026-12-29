package dev.stocktokendesk.market.quote;

import dev.stocktokendesk.chain.AbiHexFormat;
import dev.stocktokendesk.chain.AbiIntegerLimits;
import dev.stocktokendesk.market.rpc.MarketRpcFields;
import dev.stocktokendesk.market.rpc.MarketRpcFormats;
import dev.stocktokendesk.market.rpc.MarketRpcMethods;

import com.fasterxml.jackson.databind.node.ObjectNode;

import dev.stocktokendesk.market.rpc.MarketRpc;
import dev.stocktokendesk.market.rpc.MarketRpcReasons;

import com.fasterxml.jackson.databind.JsonNode;
import java.io.IOException;
import java.math.BigInteger;
import java.net.URI;

import static dev.stocktokendesk.market.rpc.MarketRpc.JSON;
import static dev.stocktokendesk.market.rpc.MarketRpc.require;

public final class V3Quoter {
    private static final int FACTORY_POOL_RESPONSE_WORDS = 1;
    private static final int QUOTE_RESPONSE_WORDS = 4;
    private static final int AMOUNT_OUT_WORD_INDEX = 0;
    private static final int PRICE_AFTER_WORD_INDEX = 1;
    private static final int INITIALIZED_TICKS_CROSSED_WORD_INDEX = 2;
    private static final int INITIALIZED_TICKS_CROSSED_BITS = Integer.SIZE;
    private static final String GET_POOL_SELECTOR = "0x1698ee82";
    private static final String QUOTE_EXACT_INPUT_SINGLE_SELECTOR = "0xc6a5026a";

    private static final String FACTORY = UniswapProtocol.V3.factoryAddress();
    private static final String QUOTER = UniswapProtocol.V3.quoterAddress();
    private static final BigInteger LOWER_LIMIT = new BigInteger("4295128740");
    private static final BigInteger UPPER_LIMIT = new BigInteger("1461446703485210103287273052203988822378723970341");
    private final MarketRpc rpc;

    public record Observation(long blockNumber, String blockHash, BigInteger amountOut) {}

    private enum UnavailableReason {
        DEFAULT("unavailable"),
        EXECUTION_REVERTED(MarketRpcReasons.EXECUTION_REVERTED),
        PARTIAL_INPUT("partial_input"),
        ZERO_OUTPUT("zero_output");

        private final String code;

        UnavailableReason(String code) {
            this.code = code;
        }
    }

    public static final class QuoteUnavailable extends IOException {
        final String reason;

        public QuoteUnavailable(String message) { this(message, UnavailableReason.DEFAULT, null); }
        private QuoteUnavailable(String message, UnavailableReason reason, Exception cause) {
            super(message, cause);
            this.reason = reason.code;
        }
    }

    public V3Quoter(MarketRpc rpc) { this.rpc = rpc; }

    public V3Quoter(URI endpoint) {
        rpc = new MarketRpc(endpoint);
    }

    public Observation quote(VerifiedRoute route, boolean buy, BigInteger amountIn) throws IOException {
        if (amountIn == null || amountIn.signum() <= 0 || amountIn.bitLength() > AbiIntegerLimits.INT256_POSITIVE_BITS) {
            throw new IllegalArgumentException("amountIn must be a positive int256");
        }
        QuoteBlock head = QuoteBlock.latest(rpc);
        ObjectNode block = head.pin();
        String fee = AbiHexFormat.word(BigInteger.valueOf(route.feePips()));
        try {
            String pool = call(FACTORY, GET_POOL_SELECTOR + AbiHexFormat.addressWord(route.currency0()) + AbiHexFormat.addressWord(route.currency1()) + fee,
                    block, FACTORY_POOL_RESPONSE_WORDS);
            require(pool.equalsIgnoreCase(AbiHexFormat.addressWord(route.poolId())), "unexpected factory pool mapping");
        } catch (IOException failure) {
            throw new SourceFailure(SourceFailure.Operation.FACTORY, failure);
        }

        String tokenIn = route.input(buy).address();
        String tokenOut = route.output(buy).address();
        String data = QUOTE_EXACT_INPUT_SINGLE_SELECTOR + AbiHexFormat.addressWord(tokenIn) + AbiHexFormat.addressWord(tokenOut) + AbiHexFormat.word(amountIn) + fee + AbiHexFormat.zeroWord();
        String result;
        try {
            result = call(QUOTER, data, block, QUOTE_RESPONSE_WORDS);
        } catch (MarketRpc.ExecutionReverted e) {
            throw new QuoteUnavailable("QuoterV2 execution reverted", UnavailableReason.EXECUTION_REVERTED, e);
        }
        BigInteger amountOut = new BigInteger(AbiHexFormat.wordAt(result, AMOUNT_OUT_WORD_INDEX), AbiHexFormat.HEX_RADIX);
        BigInteger priceAfter = new BigInteger(AbiHexFormat.wordAt(result, PRICE_AFTER_WORD_INDEX), AbiHexFormat.HEX_RADIX);
        require(priceAfter.compareTo(LOWER_LIMIT) >= 0 && priceAfter.compareTo(UPPER_LIMIT) <= 0
                && new BigInteger(AbiHexFormat.wordAt(result, INITIALIZED_TICKS_CROSSED_WORD_INDEX), AbiHexFormat.HEX_RADIX).bitLength()
                        <= INITIALIZED_TICKS_CROSSED_BITS,
                "invalid QuoterV2 tuple");
        // The pool loop can exit with unspent input at its directional price limit.
        // QuoterV2 reports only output and the terminal price, so equality is ambiguous.
        if (priceAfter.equals(route.zeroForOne(buy) ? LOWER_LIMIT : UPPER_LIMIT)) throw new QuoteUnavailable("full input consumption unconfirmed", UnavailableReason.PARTIAL_INPUT, null);
        if (amountOut.signum() == 0) throw new QuoteUnavailable("zero output", UnavailableReason.ZERO_OUTPUT, null);
        return new Observation(head.number(), head.hash(), amountOut);
    }

    private String call(String to, String data, JsonNode block, int words) throws IOException {
        ObjectNode transaction = JSON.createObjectNode().put(MarketRpcFields.TRANSACTION_TO, to).put(MarketRpcFields.DATA, data);
        String result = rpc.call(MarketRpcMethods.ETH_CALL, JSON.createArrayNode().add(transaction).add(block)).asText();
        require(MarketRpcFormats.isHexValue(result, AbiHexFormat.HEX_PREFIX_LENGTH + AbiHexFormat.WORD_HEX_LENGTH * words), "invalid ABI response");
        return result.substring(AbiHexFormat.HEX_PREFIX_LENGTH);
    }

}
