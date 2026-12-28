package dev.stocktokendesk.market.index;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import dev.stocktokendesk.market.quote.V4Quoter;
import dev.stocktokendesk.market.rpc.MarketRpc;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class RpcPoolLogProvider implements PoolLogProvider {
    private static final String V4_POOL_MANAGER = V4Quoter.POOL_MANAGER;

    private final MarketRpc rpc;

    public RpcPoolLogProvider(MarketRpc rpc) {
        this.rpc = rpc;
    }

    @Override
    public List<RawPoolLog> logs(PoolLogQuery query) throws IOException {
        ObjectNode filter = MarketRpc.JSON.createObjectNode();
        filter.put("fromBlock", quantity(query.fromBlock()));
        filter.put("toBlock", quantity(query.toBlock()));
        if (query.protocol() == PoolProtocol.V3) {
            filter.put("address", query.poolId());
            filter.putArray("topics").add(UniswapV3SwapLogDecoder.SWAP_TOPIC);
        } else {
            filter.put("address", V4_POOL_MANAGER);
            filter.putArray("topics").add(UniswapV4SwapLogDecoder.SWAP_TOPIC).add(query.poolId());
        }
        JsonNode response = rpc.call("eth_getLogs", MarketRpc.JSON.createArrayNode().add(filter));
        MarketRpc.require(response.isArray(), "expected log array");
        List<RawPoolLog> result = new ArrayList<>();
        for (JsonNode log : response) {
            result.add(parse(query, log));
        }
        return List.copyOf(result);
    }

    private static RawPoolLog parse(PoolLogQuery query, JsonNode log) throws IOException {
        String expectedAddress = query.protocol() == PoolProtocol.V3 ? query.poolId() : V4_POOL_MANAGER;
        MarketRpc.require(expectedAddress.equalsIgnoreCase(log.path("address").asText()), "unexpected log address");
        MarketRpc.require(!log.path("removed").asBoolean(true), "removed log");
        String[] topics = topics(log.path("topics"));
        String expectedTopic = query.protocol() == PoolProtocol.V3
                ? UniswapV3SwapLogDecoder.SWAP_TOPIC : UniswapV4SwapLogDecoder.SWAP_TOPIC;
        MarketRpc.require(topics.length == 3 && expectedTopic.equalsIgnoreCase(topics[0]), "unexpected log topics");
        if (query.protocol() == PoolProtocol.V4) {
            MarketRpc.require(query.poolId().equalsIgnoreCase(topics[1]), "unexpected v4 pool id");
        }
        return new RawPoolLog(query.chainId(), query.protocol(), query.poolId().toLowerCase(Locale.ROOT),
                query.tokenAddress().toLowerCase(Locale.ROOT), query.settlementTokenIsToken0(),
                MarketRpc.hash(log, "transactionHash"), (int) MarketRpc.quantity(log, "logIndex", 31),
                MarketRpc.quantity(log, "blockNumber", 63), MarketRpc.hash(log, "blockHash"),
                log.path("data").asText(), topics);
    }

    private static String[] topics(JsonNode node) throws IOException {
        MarketRpc.require(node.isArray() && node.size() == 3, "invalid topics");
        String[] result = new String[node.size()];
        for (int index = 0; index < node.size(); index++) {
            String topic = node.get(index).asText();
            MarketRpc.require(topic.matches("0x[0-9a-fA-F]{64}"), "invalid topic");
            result[index] = topic.toLowerCase(Locale.ROOT);
        }
        return result;
    }

    private static String quantity(long value) {
        return "0x" + Long.toHexString(value);
    }
}
