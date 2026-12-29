package dev.stocktokendesk.market.rpc;

public final class MarketRpcFields {
    public static final String JSON_RPC_VERSION = "jsonrpc";
    public static final String JSON_RPC_ID = "id";
    public static final String JSON_RPC_METHOD = "method";
    public static final String JSON_RPC_PARAMS = "params";
    public static final String JSON_RPC_RESULT = "result";
    public static final String JSON_RPC_ERROR = "error";
    public static final String ERROR_CODE = "code";
    public static final String ERROR_MESSAGE = "message";
    public static final String FROM_BLOCK = "fromBlock";
    public static final String TO_BLOCK = "toBlock";
    public static final String ADDRESS = "address";
    public static final String TOPICS = "topics";
    public static final String BLOCK_NUMBER = "blockNumber";
    public static final String BLOCK_HASH = "blockHash";
    public static final String BLOCK_TIMESTAMP = "timestamp";
    public static final String BLOCK_HEADER_NUMBER = "number";
    public static final String BLOCK_HEADER_HASH = "hash";
    public static final String BLOCK_PARENT_HASH = "parentHash";
    public static final String TRANSACTION_INDEX = "transactionIndex";
    public static final String LOG_INDEX = "logIndex";
    public static final String TRANSACTION_HASH = "transactionHash";
    public static final String DATA = "data";
    public static final String REMOVED = "removed";
    public static final String LATEST_BLOCK_TAG = "latest";
    public static final String REQUIRE_CANONICAL = "requireCanonical";
    public static final String TRANSACTION_TO = "to";
    public static final String VALUE = "value";

    private MarketRpcFields() {
    }
}
