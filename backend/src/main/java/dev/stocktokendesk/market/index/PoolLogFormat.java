package dev.stocktokendesk.market.index;

import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import dev.stocktokendesk.market.rpc.MarketRpc;
import dev.stocktokendesk.market.rpc.MarketRpcFields;
import java.io.IOException;

record PoolLogFormat(String eventTopic, int dataWords, String poolManagerAddress) {
    static final int TOPIC_COUNT = 3;
    private static final int EVENT_TOPIC_POSITION = 0;
    private static final int POOL_ID_TOPIC_POSITION = 1;

    String address(PoolLogQuery query) {
        return poolManagerAddress == null ? query.poolId() : poolManagerAddress;
    }

    void addTopics(ObjectNode filter, PoolLogQuery query) {
        ArrayNode topics = filter.putArray(MarketRpcFields.TOPICS).add(eventTopic);
        if (poolManagerAddress != null) {
            topics.add(query.poolId());
        }
    }

    boolean matchesEvent(String[] topics) {
        return topics.length == TOPIC_COUNT && eventTopic.equalsIgnoreCase(topics[EVENT_TOPIC_POSITION]);
    }

    void validateTopics(PoolLogQuery query, String[] topics) throws IOException {
        MarketRpc.require(matchesEvent(topics), PoolLogValidationMessages.UNEXPECTED_LOG_TOPICS);
        if (poolManagerAddress != null) {
            MarketRpc.require(query.poolId().equalsIgnoreCase(topics[POOL_ID_TOPIC_POSITION]), PoolLogValidationMessages.UNEXPECTED_V4_POOL_ID);
        }
    }
}
