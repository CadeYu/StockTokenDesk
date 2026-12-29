package dev.stocktokendesk.market.execution;

import dev.stocktokendesk.chain.EvmAddressFormat;
import dev.stocktokendesk.market.rpc.MarketRpcFields;
import dev.stocktokendesk.market.rpc.MarketRpcMethods;

import dev.stocktokendesk.api.ApiErrorCode;
import dev.stocktokendesk.api.ApiFailure;
import com.fasterxml.jackson.databind.JsonNode;
import dev.stocktokendesk.api.TradeLogFields;
import dev.stocktokendesk.market.quote.VerifiedRoute;

import dev.stocktokendesk.market.quote.QuoteAnchor;
import dev.stocktokendesk.market.quote.QuoteTerms;
import dev.stocktokendesk.market.quote.UniswapProtocol;
import dev.stocktokendesk.market.quote.V3QuoteService;
import dev.stocktokendesk.market.quote.V4QuoteService;
import dev.stocktokendesk.market.quote.QuoteServiceRegistry;
import dev.stocktokendesk.market.quote.VerifiedRoutes;
import dev.stocktokendesk.market.rpc.MarketRpc;
import dev.stocktokendesk.market.rpc.MarketRpcLimits;

import java.io.IOException;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

final class ExecutionPlans {
    private static final String RPC_GET_BLOCK_METHOD = MarketRpcMethods.ETH_GET_BLOCK_BY_NUMBER;
    private static final String ZERO_ADDRESS = EvmAddressFormat.PREFIX + "0".repeat(EvmAddressFormat.ADDRESS_HEX_LENGTH);

    private ExecutionPlans() {}

    record Request(String protocol, String pool, QuoteTerms.Direction direction, String amountInRaw, int slippageBps, String account) implements TradeLogFields {}
    record Plan(int signingChainId, String account, String recipient, QuoteAnchor quote, long deadline, int maxBlockLag,
                int ttlSeconds, String spender, RouterCall.Transaction transaction) {}

    static Plan build(Request r, V3QuoteService v3, V4QuoteService v4, MarketRpc rpc,
                      int signingChain, int ttlSeconds, int maxBlockLag) {
        return build(r, new QuoteServiceRegistry(v3, v4), rpc, signingChain, ttlSeconds, maxBlockLag);
    }

    static Plan build(Request r, QuoteServiceRegistry quotes, MarketRpc rpc,
                      int signingChain, int ttlSeconds, int maxBlockLag) {
        validate(r);
        VerifiedRoute route = VerifiedRoutes.EXECUTION.forPool(dev.stocktokendesk.RobinhoodChain.MAINNET_ID, r.protocol, r.pool);
        QuoteAnchor quote = quotes.quote(route, r.direction, r.amountInRaw, r.slippageBps);
        long deadline;
        try {
            JsonNode block = rpc.call(RPC_GET_BLOCK_METHOD,
                    MarketRpc.JSON.createArrayNode().add(MarketRpc.quantity(quote.blockNumber())).add(false));
            if (!quote.blockHash().equalsIgnoreCase(MarketRpc.hash(block, MarketRpcFields.BLOCK_HEADER_HASH))) {
                throw new ApiFailure(HttpStatus.CONFLICT, ApiErrorCode.QUOTE_BLOCK_CHANGED.value(), "Quote block changed",
                        "execution.anchor.hash_mismatch", null);
            }
            deadline = Math.addExact(MarketRpc.quantity(block, MarketRpcFields.BLOCK_TIMESTAMP, MarketRpcLimits.BLOCK_NUMBER_MAX_BITS), ttlSeconds);
        } catch (IOException failure) {
            throw new ApiFailure(HttpStatus.SERVICE_UNAVAILABLE, ApiErrorCode.EXECUTION_UNAVAILABLE.value(),
                    signingChain == dev.stocktokendesk.RobinhoodChain.MAINNET_ID ? "Mainnet execution checks unavailable" : "Fork execution checks unavailable",
                    "execution.plan_anchor." + MarketRpc.reason(failure), failure);
        }
        RouterCall.Transaction tx = RouterCall.swap(signingChain, route, r.direction == QuoteTerms.Direction.BUY, r.account, r.amountInRaw, quote.minimumOutRaw(), deadline);
        return new Plan(signingChain, r.account, r.account,
                quote, deadline, maxBlockLag, ttlSeconds, route.protocol() == UniswapProtocol.V3 ? tx.to() : RouterCall.PERMIT2, tx);
    }

    private static void validate(Request r) {
        if (r.protocol == null || r.account == null || !EvmAddressFormat.isAddress(r.account)
                || r.account.equalsIgnoreCase(ZERO_ADDRESS) ||
                r.pool == null || r.direction == null || r.amountInRaw == null) throw invalid();
    }

    private static ResponseStatusException invalid() { return new ApiFailure(HttpStatus.BAD_REQUEST, ApiErrorCode.INVALID_EXECUTION_REQUEST.value(), "Invalid execution plan request", "execution.request.invalid", null); }

}
