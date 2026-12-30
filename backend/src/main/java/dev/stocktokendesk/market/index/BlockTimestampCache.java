package dev.stocktokendesk.market.index;

import com.fasterxml.jackson.databind.JsonNode;
import dev.stocktokendesk.market.rpc.MarketRpc;
import dev.stocktokendesk.market.rpc.MarketRpcFields;
import dev.stocktokendesk.market.rpc.MarketRpcLimits;
import dev.stocktokendesk.market.rpc.MarketRpcMethods;
import java.io.IOException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

final class BlockTimestampCache {
    private static final int MAX_ENTRIES = 100_000;

    private final MarketRpc rpc;
    private final ConcurrentMap<Long, CompletableFuture<Instant>> values = new ConcurrentHashMap<>();

    BlockTimestampCache(MarketRpc rpc) {
        this.rpc = rpc;
    }

    Instant resolve(long blockNumber) throws IOException {
        return resolveAll(List.of(blockNumber)).get(blockNumber);
    }

    Map<Long, Instant> resolveAll(List<Long> blockNumbers) throws IOException {
        Set<Long> requested = new LinkedHashSet<>(blockNumbers);
        Map<Long, CompletableFuture<Instant>> pending = new HashMap<>();
        synchronized (values) {
            for (Long blockNumber : requested) {
                CompletableFuture<Instant> future = values.get(blockNumber);
                if (future == null) {
                    future = new CompletableFuture<>();
                    values.put(blockNumber, future);
                    pending.put(blockNumber, future);
                }
            }
        }
        if (!pending.isEmpty()) {
            try {
                Map<Long, Instant> fetched = rpc.blockTimestamps(new ArrayList<>(pending.keySet()));
                for (Map.Entry<Long, CompletableFuture<Instant>> entry : pending.entrySet()) {
                    entry.getValue().complete(fetched.get(entry.getKey()));
                }
            } catch (IOException | RuntimeException failure) {
                for (Map.Entry<Long, CompletableFuture<Instant>> entry : pending.entrySet()) {
                    entry.getValue().completeExceptionally(failure);
                    values.remove(entry.getKey(), entry.getValue());
                }
                throw failure;
            }
        }
        Map<Long, Instant> result = new HashMap<>();
        for (Long blockNumber : requested) {
            try {
                result.put(blockNumber, values.get(blockNumber).join());
            } catch (RuntimeException failure) {
                Throwable cause = failure.getCause();
                if (cause instanceof IOException ioFailure) throw ioFailure;
                throw failure;
            }
        }
        if (values.size() > MAX_ENTRIES) values.clear();
        return Map.copyOf(result);
    }

    void remember(long blockNumber, Instant timestamp) {
        values.putIfAbsent(blockNumber, CompletableFuture.completedFuture(timestamp));
        if (values.size() > MAX_ENTRIES) values.clear();
    }

    private Instant fetch(long blockNumber) throws IOException {
        JsonNode block = rpc.call(MarketRpcMethods.ETH_GET_BLOCK_BY_NUMBER,
                MarketRpc.blockByNumberParams(MarketRpc.quantity(blockNumber)));
        MarketRpc.require(MarketRpc.quantity(block, MarketRpcFields.BLOCK_HEADER_NUMBER,
                MarketRpcLimits.BLOCK_NUMBER_MAX_BITS) == blockNumber,
                PoolSyncMessages.UNEXPECTED_CHECKPOINT_BLOCK);
        return Instant.ofEpochSecond(MarketRpc.quantity(block, MarketRpcFields.BLOCK_TIMESTAMP,
                MarketRpcLimits.BLOCK_NUMBER_MAX_BITS));
    }
}
