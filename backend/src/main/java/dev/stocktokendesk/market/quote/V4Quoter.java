package dev.stocktokendesk.market.quote;

import static dev.stocktokendesk.chain.AbiArgument.bytes;
import static dev.stocktokendesk.chain.AbiArgument.dynamicTuple;
import static dev.stocktokendesk.chain.AbiArgument.fixed;
import static dev.stocktokendesk.chain.AbiArgument.flag;
import static dev.stocktokendesk.chain.AbiArgument.tuple;
import static dev.stocktokendesk.chain.AbiArgument.word;
import static dev.stocktokendesk.market.rpc.MarketRpc.JSON;
import static dev.stocktokendesk.market.rpc.MarketRpc.require;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import dev.stocktokendesk.api.ApiErrorCode;
import dev.stocktokendesk.chain.AbiArgument;
import dev.stocktokendesk.chain.AbiHexFormat;
import dev.stocktokendesk.chain.EvmAddressFormat;
import dev.stocktokendesk.market.rpc.MarketRpc;
import dev.stocktokendesk.market.rpc.MarketRpcFields;
import dev.stocktokendesk.market.rpc.MarketRpcFormats;
import dev.stocktokendesk.market.rpc.MarketRpcMethods;
import java.io.IOException;
import java.math.BigInteger;
import java.net.URI;

public final class V4Quoter implements ExactInputPreview.Source {
    private static final AbiArgument EMPTY_HOOK_DATA = bytes("");
    private static final int QUOTE_RESPONSE_WORDS = 2;
    private static final int AMOUNT_OUT_WORD_INDEX = 0;
    private static final String POOL_MANAGER_SELECTOR = "0xdc4c90d3";
    private static final String QUOTE_EXACT_INPUT_SINGLE_SELECTOR = "0xaa9d21cb";
    private static final String INSUFFICIENT_LIQUIDITY_SELECTOR = "7a5ed734";
    private static final String QUOTE_CALL_ERROR_SELECTOR = "0x6190b2b0";

    private static final String POOL_MANAGER = UniswapProtocol.V4.poolManagerAddress();
    private static final String QUOTER = UniswapProtocol.V4.quoterAddress();
    private final MarketRpc rpc;

    public V4Quoter(MarketRpc rpc) { this.rpc = rpc; }

    public V4Quoter(URI endpoint) { rpc = new MarketRpc(endpoint); }

    public record Observation(long blockNumber, String blockHash, BigInteger amountOut) implements ExactInputPreview.Observation {}

    public static final class QuoteUnavailable extends IOException {
        private QuoteUnavailable() { super(ApiErrorCode.INSUFFICIENT_LIQUIDITY.value()); }
        public String reason() { return getMessage(); }
    }

    @Override
    public Observation quote(VerifiedRoute route, boolean buy, BigInteger amount) throws IOException {
        if (!UniswapProtocol.V4.acceptsExactInput(amount)) {
            throw new IllegalArgumentException(QuoteMessages.V4_AMOUNT_REQUIRED);
        }
        QuoteBlock head = QuoteBlock.latest(rpc);
        ObjectNode pin = head.pin();
        try {
            require((EvmAddressFormat.PREFIX + AbiHexFormat.addressWord(POOL_MANAGER)).equalsIgnoreCase(call(POOL_MANAGER_SELECTOR, pin)), QuoteMessages.UNEXPECTED_V4_POOL_MANAGER);
        } catch (IOException failure) {
            throw new SourceFailure(SourceFailure.Operation.POOL_MANAGER, failure);
        }

        String data = QUOTE_EXACT_INPUT_SINGLE_SELECTOR + tuple(dynamicTuple(
                fixed(route.encodedKey()), flag(route.zeroForOne(buy)), word(amount), EMPTY_HOOK_DATA));
        String result;
        try {
            result = call(data, pin);
        } catch (MarketRpc.ExecutionReverted e) {
            String error = INSUFFICIENT_LIQUIDITY_SELECTOR + route.poolId().substring(AbiHexFormat.HEX_PREFIX_LENGTH);
            String wrapped = QUOTE_CALL_ERROR_SELECTOR + tuple(bytes(error));
            if (wrapped.equals(e.data()) || (EvmAddressFormat.PREFIX + error).equals(e.data())) {
                throw new QuoteUnavailable();
            }
            throw e;
        }
        require(MarketRpcFormats.isHexValue(result, AbiHexFormat.HEX_PREFIX_LENGTH + AbiHexFormat.WORD_HEX_LENGTH * QUOTE_RESPONSE_WORDS),
                QuoteMessages.INVALID_V4_QUOTE_TUPLE);
        String words = result.substring(AbiHexFormat.HEX_PREFIX_LENGTH);
        BigInteger amountOut = new BigInteger(AbiHexFormat.wordAt(words, AMOUNT_OUT_WORD_INDEX),
                AbiHexFormat.HEX_RADIX);
        require(amountOut.signum() > 0, QuoteMessages.ZERO_V4_QUOTE_OUTPUT);
        return new Observation(head.number(), head.hash(), amountOut);
    }

    private String call(String data, JsonNode block) throws IOException {
        ObjectNode tx = JSON.createObjectNode().put(MarketRpcFields.TRANSACTION_TO, QUOTER).put(MarketRpcFields.DATA, data);
        return rpc.call(MarketRpcMethods.ETH_CALL, JSON.createArrayNode().add(tx).add(block)).textValue();
    }

}
