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
    private static final String RPC_GET_LOGS_METHOD = "eth_getLogs";
    private static final String FROM_BLOCK_FIELD = "fromBlock";
    private static final String TO_BLOCK_FIELD = "toBlock";
    private static final String ADDRESS_FIELD = "address";
    private static final String TOPICS_FIELD = "topics";
    private static final String ADDRESS_LOG_FIELD = "address";
    private static final String REMOVED_LOG_FIELD = "removed";
    private static final String TRANSACTION_HASH_LOG_FIELD = "transactionHash";
    private static final String BLOCK_HASH_LOG_FIELD = "blockHash";
    private static final String DATA_LOG_FIELD = "data";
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
        filter.put(FROM_BLOCK_FIELD, quantity(query.fromBlock()));
        filter.put(TO_BLOCK_FIELD, quantity(query.toBlock()));
        if (query.protocol() == PoolProtocol.V3) {
            filter.put(ADDRESS_FIELD, query.poolId());
            filter.putArray(TOPICS_FIELD).add(UniswapV3SwapLogDecoder.SWAP_TOPIC);
        } else {
            filter.put(ADDRESS_FIELD, V4_POOL_MANAGER);
            filter.putArray(TOPICS_FIELD).add(UniswapV4SwapLogDecoder.SWAP_TOPIC).add(query.poolId());
        }
        JsonNode response = rpc.call(RPC_GET_LOGS_METHOD, MarketRpc.JSON.createArrayNode().add(filter));
        MarketRpc.require(response.isArray(), "expected log array");
        List<RawPoolLog> result = new ArrayList<>();
        for (JsonNode log : response) {
            result.add(parse(query, log));
        }
        return List.copyOf(result);
    }

    private static RawPoolLog parse(PoolLogQuery query, JsonNode log) throws IOException {
        String expectedAddress = query.protocol() == PoolProtocol.V3 ? query.poolId() : V4_POOL_MANAGER;
        MarketRpc.require(expectedAddress.equalsIgnoreCase(log.path(ADDRESS_LOG_FIELD).asText()), "unexpected log address");
        MarketRpc.require(!log.path(REMOVED_LOG_FIELD).asBoolean(REMOVED_LOG_DEFAULT), "removed log");
        String[] topics = topics(log.path(TOPICS_FIELD));
        String expectedTopic = query.protocol() == PoolProtocol.V3
                ? UniswapV3SwapLogDecoder.SWAP_TOPIC : UniswapV4SwapLogDecoder.SWAP_TOPIC;
        MarketRpc.require(topics.length == TOPIC_COUNT
                && expectedTopic.equalsIgnoreCase(topics[EVENT_TOPIC_POSITION]), "unexpected log topics");
        if (query.protocol() == PoolProtocol.V4) {
            MarketRpc.require(query.poolId().equalsIgnoreCase(topics[POOL_ID_TOPIC_POSITION]), "unexpected v4 pool id");
        }
        return new RawPoolLog(query.chainId(), query.protocol(), query.poolId().toLowerCase(Locale.ROOT),
                query.tokenAddress().toLowerCase(Locale.ROOT), query.settlementTokenIsToken0(),
                MarketRpc.hash(log, TRANSACTION_HASH_LOG_FIELD),
                (int) MarketRpc.quantity(log, "logIndex", LOG_INDEX_MAX_BITS),
                MarketRpc.quantity(log, "blockNumber", BLOCK_NUMBER_MAX_BITS),
                MarketRpc.hash(log, BLOCK_HASH_LOG_FIELD), log.path(DATA_LOG_FIELD).asText(), topics);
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
        return "0x" + Long.toHexString(value);
    }
}
