package dev.stocktokendesk.market.index;

import com.fasterxml.jackson.databind.JsonNode;
import dev.stocktokendesk.market.rpc.MarketRpc;
import dev.stocktokendesk.market.rpc.MarketRpcFields;
import dev.stocktokendesk.market.rpc.MarketRpcLimits;
import dev.stocktokendesk.market.rpc.MarketRpcMethods;
import java.io.IOException;
import java.time.Instant;
import java.util.concurrent.atomic.AtomicReference;

public final class PoolChainHeadCache {
    private final MarketRpc rpc;
    private final AtomicReference<Instant> latestTimestamp = new AtomicReference<>();

    public PoolChainHeadCache(MarketRpc rpc) {
        this.rpc = rpc;
    }

    public Instant timestampOr(Instant fallback) {
        Instant cached = latestTimestamp.get();
        return cached == null ? fallback : cached;
    }

    public void refresh() throws IOException {
        JsonNode block = rpc.call(MarketRpcMethods.ETH_GET_BLOCK_BY_NUMBER,
                MarketRpc.blockByNumberParams(MarketRpcFields.LATEST_BLOCK_TAG));
        Instant timestamp = Instant.ofEpochSecond(MarketRpc.quantity(block, MarketRpcFields.BLOCK_TIMESTAMP,
                MarketRpcLimits.BLOCK_NUMBER_MAX_BITS));
        latestTimestamp.set(timestamp);
    }
}
