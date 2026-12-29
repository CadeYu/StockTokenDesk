package dev.stocktokendesk.market.execution;

import dev.stocktokendesk.AnvilChain;
import dev.stocktokendesk.market.quote.QuoteServiceRegistry;
import dev.stocktokendesk.market.rpc.MarketRpc;

import java.io.IOException;

final class ForkExecutionService {
    static final int SIGNING_CHAIN = AnvilChain.LOCAL_ID;
    private final QuoteServiceRegistry quotes;
    private final MarketRpc rpc;
    private final int ttlSeconds;
    private final int maxBlockLag;

    ForkExecutionService(QuoteServiceRegistry quotes, MarketRpc rpc, int ttlSeconds, int maxBlockLag) {
        if (ttlSeconds <= 0 || maxBlockLag < 0) throw new IllegalArgumentException("Invalid fork quote policy");
        this.quotes = quotes;
        this.rpc = rpc;
        this.ttlSeconds = ttlSeconds;
        this.maxBlockLag = maxBlockLag;
    }

    ExecutionPlans.Plan plan(ExecutionPlans.Request request) throws IOException {
        return ExecutionPlans.build(request, quotes, rpc, SIGNING_CHAIN, ttlSeconds, maxBlockLag);
    }
}
