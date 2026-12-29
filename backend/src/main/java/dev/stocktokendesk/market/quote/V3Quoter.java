package dev.stocktokendesk.market.quote;

import static dev.stocktokendesk.chain.AbiArgument.address;
import static dev.stocktokendesk.chain.AbiArgument.tuple;
import static dev.stocktokendesk.chain.AbiArgument.word;
import static dev.stocktokendesk.market.rpc.MarketRpc.JSON;
import static dev.stocktokendesk.market.rpc.MarketRpc.require;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import dev.stocktokendesk.chain.AbiArgument;
import dev.stocktokendesk.chain.AbiHexFormat;
import dev.stocktokendesk.market.rpc.MarketRpc;
import dev.stocktokendesk.market.rpc.MarketRpcFields;
import dev.stocktokendesk.market.rpc.MarketRpcFormats;
import dev.stocktokendesk.market.rpc.MarketRpcMethods;
import dev.stocktokendesk.market.rpc.MarketRpcReasons;
import java.io.IOException;
import java.math.BigInteger;
import java.net.URI;

public final class V3Quoter implements ExactInputPreview.Source {
    private static final AbiArgument NO_PRICE_LIMIT = word(BigInteger.ZERO);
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

    public record Observation(long blockNumber, String blockHash, BigInteger amountOut) implements ExactInputPreview.Observation {}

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

    @Override
    public Observation quote(VerifiedRoute route, boolean buy, BigInteger amountIn) throws IOException {
        if (!UniswapProtocol.V3.acceptsExactInput(amountIn)) {
            throw new IllegalArgumentException(QuoteMessages.V3_AMOUNT_REQUIRED);
        }
        QuoteBlock head = QuoteBlock.latest(rpc);
        ObjectNode block = head.pin();
        AbiArgument fee = word(route.feePips());
        try {
            String lookup = GET_POOL_SELECTOR + tuple(address(route.currency0()), address(route.currency1()), fee);
            String pool = call(FACTORY, lookup, block, FACTORY_POOL_RESPONSE_WORDS);
            require(pool.equalsIgnoreCase(AbiHexFormat.addressWord(route.poolId())), QuoteMessages.UNEXPECTED_FACTORY_POOL_MAPPING);
        } catch (IOException failure) {
            throw new SourceFailure(SourceFailure.Operation.FACTORY, failure);
        }

        String data = QUOTE_EXACT_INPUT_SINGLE_SELECTOR + tuple(address(route.input(buy).address()),
                address(route.output(buy).address()), word(amountIn), fee, NO_PRICE_LIMIT);
        String result;
        try {
            result = call(QUOTER, data, block, QUOTE_RESPONSE_WORDS);
        } catch (MarketRpc.ExecutionReverted e) {
            throw new QuoteUnavailable(QuoteMessages.QUOTER_V2_EXECUTION_REVERTED, UnavailableReason.EXECUTION_REVERTED, e);
        }
        BigInteger amountOut = new BigInteger(AbiHexFormat.wordAt(result, AMOUNT_OUT_WORD_INDEX), AbiHexFormat.HEX_RADIX);
        BigInteger priceAfter = new BigInteger(AbiHexFormat.wordAt(result, PRICE_AFTER_WORD_INDEX), AbiHexFormat.HEX_RADIX);
        require(priceAfter.compareTo(LOWER_LIMIT) >= 0 && priceAfter.compareTo(UPPER_LIMIT) <= 0
                && new BigInteger(AbiHexFormat.wordAt(result, INITIALIZED_TICKS_CROSSED_WORD_INDEX), AbiHexFormat.HEX_RADIX).bitLength()
                        <= INITIALIZED_TICKS_CROSSED_BITS,
                QuoteMessages.INVALID_QUOTER_V2_TUPLE);
        // The pool loop can exit with unspent input at its directional price limit.
        // QuoterV2 reports only output and the terminal price, so equality is ambiguous.
        if (priceAfter.equals(route.zeroForOne(buy) ? LOWER_LIMIT : UPPER_LIMIT)) throw new QuoteUnavailable(QuoteMessages.FULL_INPUT_CONSUMPTION_UNCONFIRMED, UnavailableReason.PARTIAL_INPUT, null);
        if (amountOut.signum() == 0) throw new QuoteUnavailable(QuoteMessages.ZERO_OUTPUT, UnavailableReason.ZERO_OUTPUT, null);
        return new Observation(head.number(), head.hash(), amountOut);
    }

    private String call(String to, String data, JsonNode block, int words) throws IOException {
        ObjectNode transaction = JSON.createObjectNode().put(MarketRpcFields.TRANSACTION_TO, to).put(MarketRpcFields.DATA, data);
        String result = rpc.call(MarketRpcMethods.ETH_CALL, JSON.createArrayNode().add(transaction).add(block)).asText();
        require(MarketRpcFormats.isHexValue(result, AbiHexFormat.HEX_PREFIX_LENGTH + AbiHexFormat.WORD_HEX_LENGTH * words), QuoteMessages.INVALID_ABI_RESPONSE);
        return result.substring(AbiHexFormat.HEX_PREFIX_LENGTH);
    }

}
