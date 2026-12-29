package dev.stocktokendesk.market.quote;

import dev.stocktokendesk.market.rpc.MarketRpcMethods;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import dev.stocktokendesk.market.rpc.MarketRpc;
import java.io.IOException;

record QuoteBlock(long number, String hash) {
    static QuoteBlock latest(MarketRpc rpc) throws IOException {
        try {
            rpc.verifyChain();
        } catch (IOException failure) {
            throw new SourceFailure("chain", failure);
        }
        try {
            JsonNode head = rpc.call(MarketRpcMethods.ETH_GET_BLOCK_BY_NUMBER,
                    MarketRpc.JSON.createArrayNode().add("latest").add(false));
            return new QuoteBlock(MarketRpc.quantity(head, "number", 63), MarketRpc.hash(head, "hash"));
        } catch (IOException failure) {
            throw new SourceFailure("head", failure);
        }
    }

    ObjectNode pin() {
        return MarketRpc.JSON.createObjectNode().put("blockHash", hash).put("requireCanonical", true);
    }
}
