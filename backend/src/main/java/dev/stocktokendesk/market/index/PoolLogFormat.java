package dev.stocktokendesk.market.index;

import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import dev.stocktokendesk.market.rpc.MarketRpc;
import dev.stocktokendesk.market.rpc.MarketRpcFields;
import java.io.IOException;

record PoolLogFormat(String eventTopic, AddressMode addressMode, PoolTopicMode poolTopicMode,
                     String poolManagerAddress) {
    enum AddressMode {
        POOL,
        POOL_MANAGER
    }

    enum PoolTopicMode {
        NONE,
        POOL_ID
    }

    String address(PoolLogQuery query) {
        return addressMode == AddressMode.POOL ? query.poolId() : poolManagerAddress;
    }

    void addTopics(ObjectNode filter, PoolLogQuery query) {
        ArrayNode topics = filter.putArray(MarketRpcFields.TOPICS);
        topics.add(eventTopic);
        if (poolTopicMode == PoolTopicMode.POOL_ID) {
            topics.add(query.poolId());
        }
    }

    void validateTopics(PoolLogQuery query, String[] topics) throws IOException {
        MarketRpc.require(topics.length == RpcPoolLogProvider.TOPIC_COUNT
                && eventTopic.equalsIgnoreCase(topics[RpcPoolLogProvider.EVENT_TOPIC_POSITION]),
                "unexpected log topics");
        if (poolTopicMode == PoolTopicMode.POOL_ID) {
            MarketRpc.require(query.poolId().equalsIgnoreCase(topics[RpcPoolLogProvider.POOL_ID_TOPIC_POSITION]),
                    "unexpected v4 pool id");
        }
    }
}
