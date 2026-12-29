package dev.stocktokendesk.market.quote;

import dev.stocktokendesk.market.rpc.MarketRpcFields;
import dev.stocktokendesk.market.rpc.MarketRpcMethods;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import dev.stocktokendesk.market.rpc.MarketRpc;
import dev.stocktokendesk.market.rpc.MarketRpcLimits;
import java.io.IOException;

record QuoteBlock(long number, String hash) {
    static QuoteBlock latest(MarketRpc rpc) throws IOException {
        try {
            rpc.verifyChain();
        } catch (IOException failure) {
            throw new SourceFailure(SourceFailure.Operation.CHAIN, failure);
        }
        try {
            JsonNode head = rpc.call(MarketRpcMethods.ETH_GET_BLOCK_BY_NUMBER,
                    MarketRpc.blockByNumberParams(MarketRpcFields.LATEST_BLOCK_TAG));
            return new QuoteBlock(MarketRpc.quantity(head, MarketRpcFields.BLOCK_HEADER_NUMBER, MarketRpcLimits.BLOCK_NUMBER_MAX_BITS), MarketRpc.hash(head, MarketRpcFields.BLOCK_HEADER_HASH));
        } catch (IOException failure) {
            throw new SourceFailure(SourceFailure.Operation.HEAD, failure);
        }
    }

    ObjectNode pin() {
        return MarketRpc.JSON.createObjectNode().put(MarketRpcFields.BLOCK_HASH, hash).put(MarketRpcFields.REQUIRE_CANONICAL, true);
    }
}
