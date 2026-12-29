package dev.stocktokendesk.market.index;

import dev.stocktokendesk.market.rpc.MarketRpcFields;
import dev.stocktokendesk.market.rpc.MarketRpcFormats;
import dev.stocktokendesk.market.rpc.MarketRpcMethods;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import dev.stocktokendesk.market.rpc.MarketRpc;
import dev.stocktokendesk.market.rpc.MarketRpcLimits;
import dev.stocktokendesk.market.quote.UniswapProtocol;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Locale;

public final class RpcPoolLogProvider implements PoolLogProvider {
    private static final int TOPIC_COUNT = 3;
    private static final int EVENT_TOPIC_POSITION = 0;
    private static final int POOL_ID_TOPIC_POSITION = 1;
    private static final boolean REMOVED_LOG_DEFAULT = true;
    private static final String V4_POOL_MANAGER = UniswapProtocol.V4.poolManagerAddress();
    private static final Map<PoolProtocol, ProtocolLogFormat> FORMATS = Map.of(
            PoolProtocol.V3, new ProtocolLogFormat(UniswapV3SwapLogDecoder.SWAP_TOPIC, AddressMode.POOL, PoolTopicMode.NONE),
            PoolProtocol.V4, new ProtocolLogFormat(UniswapV4SwapLogDecoder.SWAP_TOPIC, AddressMode.POOL_MANAGER, PoolTopicMode.POOL_ID));

    private final MarketRpc rpc;

    public RpcPoolLogProvider(MarketRpc rpc) {
        this.rpc = rpc;
    }

    @Override
    public List<RawPoolLog> logs(PoolLogQuery query) throws IOException {
        ObjectNode filter = MarketRpc.JSON.createObjectNode();
        filter.put(MarketRpcFields.FROM_BLOCK, MarketRpc.quantity(query.fromBlock()));
        filter.put(MarketRpcFields.TO_BLOCK, MarketRpc.quantity(query.toBlock()));
        ProtocolLogFormat format = format(query.protocol());
        filter.put(MarketRpcFields.ADDRESS, format.address(query));
        format.addTopics(filter, query);
        JsonNode response = rpc.call(MarketRpcMethods.ETH_GET_LOGS, MarketRpc.JSON.createArrayNode().add(filter));
        MarketRpc.require(response.isArray(), "expected log array");
        List<RawPoolLog> result = new ArrayList<>();
        for (JsonNode log : response) {
            result.add(parse(query, log));
        }
        return List.copyOf(result);
    }

    private static RawPoolLog parse(PoolLogQuery query, JsonNode log) throws IOException {
        ProtocolLogFormat format = format(query.protocol());
        MarketRpc.require(format.address(query).equalsIgnoreCase(log.path(MarketRpcFields.ADDRESS).asText()), "unexpected log address");
        MarketRpc.require(!log.path(MarketRpcFields.REMOVED).asBoolean(REMOVED_LOG_DEFAULT), "removed log");
        String[] topics = topics(log.path(MarketRpcFields.TOPICS));
        format.validateTopics(query, topics);
        return new RawPoolLog(query.chainId(), query.protocol(), query.poolId().toLowerCase(Locale.ROOT),
                query.tokenAddress().toLowerCase(Locale.ROOT), query.settlementTokenIsToken0(),
                MarketRpc.hash(log, MarketRpcFields.TRANSACTION_HASH),
                (int) MarketRpc.quantity(log, MarketRpcFields.LOG_INDEX, MarketRpcLimits.LOG_INDEX_MAX_BITS),
                MarketRpc.quantity(log, MarketRpcFields.BLOCK_NUMBER, MarketRpcLimits.BLOCK_NUMBER_MAX_BITS),
                MarketRpc.hash(log, MarketRpcFields.BLOCK_HASH), log.path(MarketRpcFields.DATA).asText(), topics);
    }

    private static ProtocolLogFormat format(PoolProtocol protocol) throws IOException {
        ProtocolLogFormat format = FORMATS.get(protocol);
        if (format == null) {
            throw new IOException("Unsupported pool protocol: " + protocol);
        }
        return format;
    }

    private enum AddressMode {
        POOL,
        POOL_MANAGER
    }

    private enum PoolTopicMode {
        NONE,
        POOL_ID
    }

    private record ProtocolLogFormat(String eventTopic, AddressMode addressMode, PoolTopicMode poolTopicMode) {
        private String address(PoolLogQuery query) {
            return addressMode == AddressMode.POOL ? query.poolId() : V4_POOL_MANAGER;
        }

        private void addTopics(ObjectNode filter, PoolLogQuery query) {
            ArrayNode topics = filter.putArray(MarketRpcFields.TOPICS);
            topics.add(eventTopic);
            if (poolTopicMode == PoolTopicMode.POOL_ID) {
                topics.add(query.poolId());
            }
        }

        private void validateTopics(PoolLogQuery query, String[] topics) throws IOException {
            MarketRpc.require(topics.length == TOPIC_COUNT
                    && eventTopic.equalsIgnoreCase(topics[EVENT_TOPIC_POSITION]), "unexpected log topics");
            if (poolTopicMode == PoolTopicMode.POOL_ID) {
                MarketRpc.require(query.poolId().equalsIgnoreCase(topics[POOL_ID_TOPIC_POSITION]), "unexpected v4 pool id");
            }
        }
    }

    private static String[] topics(JsonNode node) throws IOException {
        MarketRpc.require(node.isArray() && node.size() == TOPIC_COUNT, "invalid topics");
        String[] result = new String[node.size()];
        for (int index = 0; index < node.size(); index++) {
            String topic = node.get(index).asText();
            MarketRpc.require(MarketRpcFormats.TOPIC.matcher(topic).matches(), "invalid topic");
            result[index] = topic.toLowerCase(Locale.ROOT);
        }
        return result;
    }

}
