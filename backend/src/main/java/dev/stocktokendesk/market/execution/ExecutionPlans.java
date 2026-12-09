package dev.stocktokendesk.market.execution;

import com.fasterxml.jackson.databind.JsonNode;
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
    private ExecutionPlans() {}

    record Request(String protocol, String pool, QuoteTerms.Direction direction, String amountInRaw, int slippageBps, String account) {}
    record Plan(int signingChainId, String account, String recipient, QuoteAnchor quote, long deadline, int maxBlockLag,
                int ttlSeconds, String spender, RouterCall.Transaction transaction) {}

    static Plan build(Request r, V3QuoteService v3, V4QuoteService v4, MarketRpc rpc,
                      int signingChain, int ttlSeconds, int maxBlockLag) throws IOException {
        validate(r);
        VerifiedRoute route = VerifiedRoutes.EXECUTION.forPool(dev.stocktokendesk.RobinhoodChain.MAINNET_ID, r.protocol, r.pool);
        boolean isV3 = route.protocol() == UniswapProtocol.V3;
        QuoteAnchor quote = isV3 ? v3.quote(route, r.direction, r.amountInRaw, r.slippageBps)
                : v4.quote(route, r.direction, r.amountInRaw, r.slippageBps);
        JsonNode block = rpc.call("eth_getBlockByNumber", MarketRpc.JSON.createArrayNode().add("0x" + Long.toHexString(quote.blockNumber())).add(false));
        if (!quote.blockHash().equalsIgnoreCase(MarketRpc.hash(block, "hash"))) throw new ResponseStatusException(HttpStatus.CONFLICT, "Quote block changed");
        long deadline = Math.addExact(MarketRpc.quantity(block, "timestamp", 63), ttlSeconds);
        RouterCall.Transaction tx = RouterCall.swap(signingChain, route, r.direction == QuoteTerms.Direction.BUY, r.account, r.amountInRaw, quote.minimumOutRaw(), deadline);
        return new Plan(signingChain, r.account, r.account,
                quote, deadline, maxBlockLag, ttlSeconds, isV3 ? tx.to() : RouterCall.PERMIT2, tx);
    }

    private static void validate(Request r) {
        if (r.protocol == null || r.account == null || !r.account.matches("0x[0-9a-fA-F]{40}") || r.account.matches("0x0{40}") ||
                r.pool == null || r.direction == null || r.amountInRaw == null) throw invalid();
    }

    private static ResponseStatusException invalid() { return new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid execution plan request"); }
}
