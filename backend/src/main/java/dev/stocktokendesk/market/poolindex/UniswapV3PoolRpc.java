package dev.stocktokendesk.market.poolindex;

import dev.stocktokendesk.market.rpc.MarketRpcMethods;

import com.fasterxml.jackson.databind.node.ObjectNode;

import dev.stocktokendesk.market.rpc.MarketRpc;

import com.fasterxml.jackson.databind.JsonNode;
import java.io.IOException;
import java.math.BigInteger;
import java.net.URI;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.List;

import static dev.stocktokendesk.market.rpc.MarketRpc.*;

public final class UniswapV3PoolRpc implements PoolChain {
    private static final String RPC_GET_BLOCK_METHOD = MarketRpcMethods.ETH_GET_BLOCK_BY_NUMBER;
    private static final String RPC_GET_LOGS_METHOD = MarketRpcMethods.ETH_GET_LOGS;
    private static final String BLOCK_HASH_FIELD = "blockHash";
    private static final String BLOCK_NUMBER_FIELD = "blockNumber";
    private static final String TRANSACTION_INDEX_FIELD = "transactionIndex";
    private static final String LOG_INDEX_FIELD = "logIndex";
    private static final String TRANSACTION_HASH_FIELD = "transactionHash";
    private static final String ADDRESS_FIELD = "address";
    private static final String TOPICS_FIELD = "topics";
    private static final String DATA_FIELD = "data";
    private static final String REMOVED_FIELD = "removed";
    private static final int HEX_PREFIX_LENGTH = 2;
    private static final int HEX_CHARS_PER_BYTE = 2;
    private static final int ABI_WORD_BYTES = 32;
    private static final int ABI_ADDRESS_PADDING_HEX_LENGTH = 24;
    private static final int ABI_ADDRESS_HEX_LENGTH = 40;
    private static final int BLOCK_HEIGHT_BITS = Long.SIZE - 1;
    private static final int LOG_INDEX_BITS = Integer.SIZE - 1;
    private static final int SWAP_TOPIC_COUNT = 3;
    private static final int SWAP_TOPIC_POSITION = 0;
    private static final int FIRST_INDEXED_TOPIC_POSITION = 1;
    private static final int SQRT_PRICE_BITS = 160;
    private static final int LIQUIDITY_BITS = 128;
    private static final int SIGNED_TICK_BITS = 24;
    private static final int SWAP_DATA_WORDS = 5;
    private static final String SWAP_TOPIC = "0xc42079f94a6350d7e6235f29174924f928cc2ac818eb64fed8004e115fbcca67";
    private final MarketRpc rpc;
    private final IndexedPool pool;

    public UniswapV3PoolRpc(URI endpoint) {
        this(endpoint, IndexedPool.RBLX_USDG_V3);
    }

    public UniswapV3PoolRpc(URI endpoint, IndexedPool pool) {
        rpc = new MarketRpc(endpoint);
        this.pool = pool;
    }

    @Override
    public Header header(long height) throws IOException {
        require(height >= 0, "negative block height");
        rpc.verifyChain();
        JsonNode result = rpc.call(RPC_GET_BLOCK_METHOD, JSON.createArrayNode().add(quantityHex(height)).add(false));
        require(quantity(result, "number", BLOCK_HEIGHT_BITS) == height, "unexpected block number");
        return new Header(height, hash(result, "hash"), hash(result, "parentHash"), quantity(result, "timestamp", BLOCK_HEIGHT_BITS));
    }

    @Override
    public List<Swap> swaps(Header block) throws IOException {
        rpc.verifyChain();
        ObjectNode filter = JSON.createObjectNode().put(BLOCK_HASH_FIELD, block.hash()).put(ADDRESS_FIELD, pool.address());
        filter.putArray(TOPICS_FIELD).add(SWAP_TOPIC);
        JsonNode logs = rpc.call(RPC_GET_LOGS_METHOD, JSON.createArrayNode().add(filter));
        require(logs.isArray(), "expected log array");
        ArrayList<PoolChain.Swap> swaps = new ArrayList<Swap>();
        HashSet<Integer> indices = new HashSet<Integer>();
        for (JsonNode log : logs) {
            require(pool.address().equalsIgnoreCase(log.path(ADDRESS_FIELD).textValue()), "unexpected pool");
            require(hash(log, BLOCK_HASH_FIELD).equalsIgnoreCase(block.hash())
                    && quantity(log, BLOCK_NUMBER_FIELD, BLOCK_HEIGHT_BITS) == block.height(), "unexpected log block");
            require(log.path(REMOVED_FIELD).isBoolean() && !log.get(REMOVED_FIELD).booleanValue(), "missing or removed log");
            quantity(log, TRANSACTION_INDEX_FIELD, LOG_INDEX_BITS);
            int index = (int) quantity(log, LOG_INDEX_FIELD, LOG_INDEX_BITS);
            require(indices.add(index), "duplicate block log index");
            JsonNode topics = log.path(TOPICS_FIELD);
            require(topics.isArray() && topics.size() == SWAP_TOPIC_COUNT
                    && SWAP_TOPIC.equalsIgnoreCase(topics.get(SWAP_TOPIC_POSITION).textValue()), "unexpected Swap topics");
            for (int i = FIRST_INDEXED_TOPIC_POSITION; i < topics.size(); i++) {
                require(topics.get(i).asText().matches("0x0{" + ABI_ADDRESS_PADDING_HEX_LENGTH + "}[a-fA-F0-9]{"
                        + ABI_ADDRESS_HEX_LENGTH + "}"), "invalid indexed address");
            }
            String data = log.path(DATA_FIELD).asText();
            require(data.startsWith("0x")
                    && data.length() == HEX_PREFIX_LENGTH + SWAP_DATA_WORDS * ABI_WORD_BYTES * HEX_CHARS_PER_BYTE,
                    "invalid Swap data length");
            ByteBuffer payload;
            try {
                payload = ByteBuffer.wrap(HexFormat.of().parseHex(data, HEX_PREFIX_LENGTH, data.length()));
            } catch (IllegalArgumentException invalidHex) {
                throw new IOException("invalid Swap data encoding", invalidHex);
            }
            BigInteger amount0 = new BigInteger(nextWord(payload));
            BigInteger amount1 = new BigInteger(nextWord(payload));
            BigInteger sqrtPriceX96 = new BigInteger(1, nextWord(payload));
            BigInteger liquidity = new BigInteger(1, nextWord(payload));
            BigInteger tick = new BigInteger(nextWord(payload));
            require(sqrtPriceX96.bitLength() <= SQRT_PRICE_BITS && liquidity.bitLength() <= LIQUIDITY_BITS && tick.bitLength() < SIGNED_TICK_BITS,
                    "invalid Swap ABI padding");
            swaps.add(new Swap(hash(log, TRANSACTION_HASH_FIELD), index, log.toString(), amount0, amount1));
        }
        swaps.sort(Comparator.comparingInt(Swap::logIndex));
        return List.copyOf(swaps);
    }

    private static byte[] nextWord(ByteBuffer payload) {
        byte[] word = new byte[ABI_WORD_BYTES];
        payload.get(word);
        return word;
    }

    private static String quantityHex(long value) {
        return "0x" + Long.toHexString(value);
    }
}
