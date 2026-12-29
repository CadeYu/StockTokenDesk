package dev.stocktokendesk.market.execution;

import dev.stocktokendesk.AnvilChain;
import dev.stocktokendesk.market.quote.QuoteServiceRegistry;
import dev.stocktokendesk.market.rpc.MarketRpc;

import java.io.IOException;

final class ForkExecutionService {
    static final int SIGNING_CHAIN = AnvilChain.LOCAL_ID;
    private final QuoteServiceRegistry quotes;
    private final MarketRpc rpc;
    private final QuoteExecutionPolicy policy;

    ForkExecutionService(QuoteServiceRegistry quotes, MarketRpc rpc, QuoteExecutionPolicy policy) {
        this.quotes = quotes;
        this.rpc = rpc;
        this.policy = policy;
    }

    ExecutionPlans.Plan plan(ExecutionPlans.Request request) throws IOException {
        return ExecutionPlans.build(request, quotes, rpc, SIGNING_CHAIN, policy.ttlSeconds(), policy.maxBlockLag());
    }
}
