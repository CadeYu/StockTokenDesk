package dev.stocktokendesk.market.index;

import dev.stocktokendesk.market.rpc.MarketRpcFields;
import dev.stocktokendesk.market.rpc.MarketRpcMethods;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import dev.stocktokendesk.market.quote.V4Quoter;
import dev.stocktokendesk.market.rpc.MarketRpc;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class RpcPoolLogProvider implements PoolLogProvider {
    private static final int TOPIC_COUNT = 3;
    private static final int EVENT_TOPIC_POSITION = 0;
    private static final int POOL_ID_TOPIC_POSITION = 1;
    private static final int TOPIC_HEX_LENGTH = 64;
    private static final int LOG_INDEX_MAX_BITS = Integer.SIZE - 1;
    private static final int BLOCK_NUMBER_MAX_BITS = Long.SIZE - 1;
    private static final boolean REMOVED_LOG_DEFAULT = true;
    private static final String V4_POOL_MANAGER = V4Quoter.POOL_MANAGER;

    private final MarketRpc rpc;

    public RpcPoolLogProvider(MarketRpc rpc) {
        this.rpc = rpc;
    }

    @Override
    public List<RawPoolLog> logs(PoolLogQuery query) throws IOException {
        ObjectNode filter = MarketRpc.JSON.createObjectNode();
        filter.put(MarketRpcFields.FROM_BLOCK, quantity(query.fromBlock()));
        filter.put(MarketRpcFields.TO_BLOCK, quantity(query.toBlock()));
        if (query.protocol() == PoolProtocol.V3) {
            filter.put(MarketRpcFields.ADDRESS, query.poolId());
            filter.putArray(MarketRpcFields.TOPICS).add(UniswapV3SwapLogDecoder.SWAP_TOPIC);
        } else {
            filter.put(MarketRpcFields.ADDRESS, V4_POOL_MANAGER);
            filter.putArray(MarketRpcFields.TOPICS).add(UniswapV4SwapLogDecoder.SWAP_TOPIC).add(query.poolId());
        }
        JsonNode response = rpc.call(MarketRpcMethods.ETH_GET_LOGS, MarketRpc.JSON.createArrayNode().add(filter));
        MarketRpc.require(response.isArray(), "expected log array");
        List<RawPoolLog> result = new ArrayList<>();
        for (JsonNode log : response) {
            result.add(parse(query, log));
        }
        return List.copyOf(result);
    }

    private static RawPoolLog parse(PoolLogQuery query, JsonNode log) throws IOException {
        String expectedAddress = query.protocol() == PoolProtocol.V3 ? query.poolId() : V4_POOL_MANAGER;
        MarketRpc.require(expectedAddress.equalsIgnoreCase(log.path(MarketRpcFields.ADDRESS).asText()), "unexpected log address");
        MarketRpc.require(!log.path(MarketRpcFields.REMOVED).asBoolean(REMOVED_LOG_DEFAULT), "removed log");
        String[] topics = topics(log.path(MarketRpcFields.TOPICS));
        String expectedTopic = query.protocol() == PoolProtocol.V3
                ? UniswapV3SwapLogDecoder.SWAP_TOPIC : UniswapV4SwapLogDecoder.SWAP_TOPIC;
        MarketRpc.require(topics.length == TOPIC_COUNT
                && expectedTopic.equalsIgnoreCase(topics[EVENT_TOPIC_POSITION]), "unexpected log topics");
        if (query.protocol() == PoolProtocol.V4) {
            MarketRpc.require(query.poolId().equalsIgnoreCase(topics[POOL_ID_TOPIC_POSITION]), "unexpected v4 pool id");
        }
        return new RawPoolLog(query.chainId(), query.protocol(), query.poolId().toLowerCase(Locale.ROOT),
                query.tokenAddress().toLowerCase(Locale.ROOT), query.settlementTokenIsToken0(),
                MarketRpc.hash(log, MarketRpcFields.TRANSACTION_HASH),
                (int) MarketRpc.quantity(log, MarketRpcFields.LOG_INDEX, LOG_INDEX_MAX_BITS),
                MarketRpc.quantity(log, MarketRpcFields.BLOCK_NUMBER, BLOCK_NUMBER_MAX_BITS),
                MarketRpc.hash(log, MarketRpcFields.BLOCK_HASH), log.path(MarketRpcFields.DATA).asText(), topics);
    }

    private static String[] topics(JsonNode node) throws IOException {
        MarketRpc.require(node.isArray() && node.size() == TOPIC_COUNT, "invalid topics");
        String[] result = new String[node.size()];
        for (int index = 0; index < node.size(); index++) {
            String topic = node.get(index).asText();
            MarketRpc.require(topic.matches("0x[0-9a-fA-F]{" + TOPIC_HEX_LENGTH + "}"), "invalid topic");
            result[index] = topic.toLowerCase(Locale.ROOT);
        }
        return result;
    }

    private static String quantity(long value) {
        return MarketRpc.quantity(value);
    }
}
