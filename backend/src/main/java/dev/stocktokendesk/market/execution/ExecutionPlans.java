package dev.stocktokendesk.market.execution;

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
import dev.stocktokendesk.market.quote.VerifiedRoutes;
import dev.stocktokendesk.market.rpc.MarketRpc;

import java.io.IOException;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

final class ExecutionPlans {
    private static final String RPC_GET_BLOCK_METHOD = MarketRpcMethods.ETH_GET_BLOCK_BY_NUMBER;
    private static final String BLOCK_HASH_FIELD = "hash";
    private static final String BLOCK_TIMESTAMP_FIELD = "timestamp";
    private static final int BLOCK_NUMBER_MAX_BITS = Long.SIZE - 1;
    private static final int ADDRESS_HEX_LENGTH = 40;
    private static final String ZERO_ADDRESS = "0x" + "0".repeat(ADDRESS_HEX_LENGTH);
    private static final java.util.regex.Pattern ADDRESS = java.util.regex.Pattern.compile(
            "0x[0-9a-fA-F]{" + ADDRESS_HEX_LENGTH + "}");

    private ExecutionPlans() {}

    record Request(String protocol, String pool, QuoteTerms.Direction direction, String amountInRaw, int slippageBps, String account) implements TradeLogFields {}
    record Plan(int signingChainId, String account, String recipient, QuoteAnchor quote, long deadline, int maxBlockLag,
                int ttlSeconds, String spender, RouterCall.Transaction transaction) {}

    static Plan build(Request r, V3QuoteService v3, V4QuoteService v4, MarketRpc rpc,
                      int signingChain, int ttlSeconds, int maxBlockLag) {
        validate(r);
        VerifiedRoute route = VerifiedRoutes.EXECUTION.forPool(dev.stocktokendesk.RobinhoodChain.MAINNET_ID, r.protocol, r.pool);
        boolean isV3 = route.protocol() == UniswapProtocol.V3;
        QuoteAnchor quote = isV3 ? v3.quote(route, r.direction, r.amountInRaw, r.slippageBps)
                : v4.quote(route, r.direction, r.amountInRaw, r.slippageBps);
        long deadline;
        try {
            JsonNode block = rpc.call(RPC_GET_BLOCK_METHOD,
                    MarketRpc.JSON.createArrayNode().add(quantityHex(quote.blockNumber())).add(false));
            if (!quote.blockHash().equalsIgnoreCase(MarketRpc.hash(block, BLOCK_HASH_FIELD))) {
                throw new ApiFailure(HttpStatus.CONFLICT, ApiErrorCode.QUOTE_BLOCK_CHANGED.value(), "Quote block changed",
                        "execution.anchor.hash_mismatch", null);
            }
            deadline = Math.addExact(MarketRpc.quantity(block, BLOCK_TIMESTAMP_FIELD, BLOCK_NUMBER_MAX_BITS), ttlSeconds);
        } catch (IOException failure) {
            throw new ApiFailure(HttpStatus.SERVICE_UNAVAILABLE, ApiErrorCode.EXECUTION_UNAVAILABLE.value(),
                    signingChain == dev.stocktokendesk.RobinhoodChain.MAINNET_ID ? "Mainnet execution checks unavailable" : "Fork execution checks unavailable",
                    "execution.plan_anchor." + MarketRpc.reason(failure), failure);
        }
        RouterCall.Transaction tx = RouterCall.swap(signingChain, route, r.direction == QuoteTerms.Direction.BUY, r.account, r.amountInRaw, quote.minimumOutRaw(), deadline);
        return new Plan(signingChain, r.account, r.account,
                quote, deadline, maxBlockLag, ttlSeconds, isV3 ? tx.to() : RouterCall.PERMIT2, tx);
    }

    private static void validate(Request r) {
        if (r.protocol == null || r.account == null || !ADDRESS.matcher(r.account).matches()
                || r.account.equalsIgnoreCase(ZERO_ADDRESS) ||
                r.pool == null || r.direction == null || r.amountInRaw == null) throw invalid();
    }

    private static ResponseStatusException invalid() { return new ApiFailure(HttpStatus.BAD_REQUEST, ApiErrorCode.INVALID_EXECUTION_REQUEST.value(), "Invalid execution plan request", "execution.request.invalid", null); }

    private static String quantityHex(long value) {
        return "0x" + Long.toHexString(value);
    }
}
