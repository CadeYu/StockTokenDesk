package dev.stocktokendesk.market.execution;

import dev.stocktokendesk.AnvilChain;
import dev.stocktokendesk.market.quote.V3QuoteService;
import dev.stocktokendesk.market.quote.V4QuoteService;
import dev.stocktokendesk.market.rpc.MarketRpc;

import java.io.IOException;

final class ForkExecutionService {
    static final int SIGNING_CHAIN = AnvilChain.LOCAL_ID;
    private final V3QuoteService v3;
    private final V4QuoteService v4;
    private final MarketRpc rpc;
    private final int ttlSeconds;
    private final int maxBlockLag;

    ForkExecutionService(V3QuoteService v3, V4QuoteService v4, MarketRpc rpc, int ttlSeconds, int maxBlockLag) {
        if (ttlSeconds <= 0 || maxBlockLag < 0) throw new IllegalArgumentException("Invalid fork quote policy");
        this.v3 = v3;
        this.v4 = v4;
        this.rpc = rpc;
        this.ttlSeconds = ttlSeconds;
        this.maxBlockLag = maxBlockLag;
    }

    ExecutionPlans.Plan plan(ExecutionPlans.Request request) throws IOException {
        return ExecutionPlans.build(request, v3, v4, rpc, SIGNING_CHAIN, ttlSeconds, maxBlockLag);
    }
}
