package dev.stocktokendesk.market.index;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import dev.stocktokendesk.market.rpc.MarketRpc;
import dev.stocktokendesk.market.rpc.MarketRpcFields;
import dev.stocktokendesk.market.rpc.MarketRpcFormats;
import dev.stocktokendesk.market.rpc.MarketRpcLimits;
import dev.stocktokendesk.market.rpc.MarketRpcMethods;
import dev.stocktokendesk.market.rpc.MarketRpcValidationMessages;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class RpcPoolLogProvider implements PoolLogProvider {
    private static final boolean REMOVED_LOG_DEFAULT = true;

    private final MarketRpc rpc;

    public RpcPoolLogProvider(MarketRpc rpc) {
        this.rpc = rpc;
    }

    @Override
    public List<RawPoolLog> logs(PoolLogQuery query) throws IOException {
        ObjectNode filter = MarketRpc.JSON.createObjectNode();
        filter.put(MarketRpcFields.FROM_BLOCK, MarketRpc.quantity(query.fromBlock()));
        filter.put(MarketRpcFields.TO_BLOCK, MarketRpc.quantity(query.toBlock()));
        PoolLogFormat format = query.protocol().logFormat();
        filter.put(MarketRpcFields.ADDRESS, format.address(query));
        format.addTopics(filter, query);
        JsonNode response = rpc.call(MarketRpcMethods.ETH_GET_LOGS, MarketRpc.JSON.createArrayNode().add(filter));
        MarketRpc.require(response.isArray(), MarketRpcValidationMessages.EXPECTED_LOG_ARRAY);
        List<RawPoolLog> result = new ArrayList<>();
        for (JsonNode log : response) {
            result.add(parse(query, format, log));
        }
        return List.copyOf(result);
    }

    private static RawPoolLog parse(PoolLogQuery query, PoolLogFormat format, JsonNode log) throws IOException {
        MarketRpc.require(format.address(query).equalsIgnoreCase(log.path(MarketRpcFields.ADDRESS).asText()), PoolLogValidationMessages.UNEXPECTED_LOG_ADDRESS);
        MarketRpc.require(!log.path(MarketRpcFields.REMOVED).asBoolean(REMOVED_LOG_DEFAULT), PoolLogValidationMessages.REMOVED_LOG);
        String[] topics = topics(log.path(MarketRpcFields.TOPICS));
        format.validateTopics(query, topics);
        return new RawPoolLog(query.chainId(), query.protocol(), query.poolId().toLowerCase(Locale.ROOT),
                query.tokenAddress().toLowerCase(Locale.ROOT), query.settlementTokenIsToken0(),
                MarketRpc.hash(log, MarketRpcFields.TRANSACTION_HASH),
                (int) MarketRpc.quantity(log, MarketRpcFields.LOG_INDEX, MarketRpcLimits.LOG_INDEX_MAX_BITS),
                MarketRpc.quantity(log, MarketRpcFields.BLOCK_NUMBER, MarketRpcLimits.BLOCK_NUMBER_MAX_BITS),
                MarketRpc.hash(log, MarketRpcFields.BLOCK_HASH), log.path(MarketRpcFields.DATA).asText(), topics);
    }

    private static String[] topics(JsonNode node) throws IOException {
        MarketRpc.require(node.isArray() && node.size() == PoolLogFormat.TOPIC_COUNT, PoolLogValidationMessages.INVALID_TOPICS);
        String[] result = new String[node.size()];
        for (int index = 0; index < node.size(); index++) {
            String topic = node.get(index).asText();
            MarketRpc.require(MarketRpcFormats.TOPIC.matcher(topic).matches(), PoolLogValidationMessages.INVALID_TOPIC);
            result[index] = topic.toLowerCase(Locale.ROOT);
        }
        return result;
    }

}
