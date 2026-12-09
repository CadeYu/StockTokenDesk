package dev.stocktokendesk.market.poolindex;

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
    private static final int ABI_WORD_BYTES = 32;
    private static final int BLOCK_HEIGHT_BITS = Long.SIZE - 1;
    private static final int LOG_INDEX_BITS = Integer.SIZE - 1;
    private static final int SWAP_TOPIC_COUNT = 3;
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
        JsonNode result = rpc.call("eth_getBlockByNumber", JSON.createArrayNode().add("0x" + Long.toHexString(height)).add(false));
        require(quantity(result, "number", BLOCK_HEIGHT_BITS) == height, "unexpected block number");
        return new Header(height, hash(result, "hash"), hash(result, "parentHash"), quantity(result, "timestamp", BLOCK_HEIGHT_BITS));
    }

    @Override
    public List<Swap> swaps(Header block) throws IOException {
        rpc.verifyChain();
        ObjectNode filter = JSON.createObjectNode().put("blockHash", block.hash()).put("address", pool.address());
        filter.putArray("topics").add(SWAP_TOPIC);
        JsonNode logs = rpc.call("eth_getLogs", JSON.createArrayNode().add(filter));
        require(logs.isArray(), "expected log array");
        ArrayList<PoolChain.Swap> swaps = new ArrayList<Swap>();
        HashSet<Integer> indices = new HashSet<Integer>();
        for (JsonNode log : logs) {
            require(pool.address().equalsIgnoreCase(log.path("address").textValue()), "unexpected pool");
            require(hash(log, "blockHash").equalsIgnoreCase(block.hash())
                    && quantity(log, "blockNumber", BLOCK_HEIGHT_BITS) == block.height(), "unexpected log block");
            require(log.path("removed").isBoolean() && !log.get("removed").booleanValue(), "missing or removed log");
            quantity(log, "transactionIndex", LOG_INDEX_BITS);
            int index = (int) quantity(log, "logIndex", LOG_INDEX_BITS);
            require(indices.add(index), "duplicate block log index");
            JsonNode topics = log.path("topics");
            require(topics.isArray() && topics.size() == SWAP_TOPIC_COUNT && SWAP_TOPIC.equalsIgnoreCase(topics.get(0).textValue()), "unexpected Swap topics");
            for (int i = 1; i < topics.size(); i++) {
                require(topics.get(i).asText().matches("0x0{24}[a-fA-F0-9]{40}"), "invalid indexed address");
            }
            String data = log.path("data").asText();
            require(data.startsWith("0x") && data.length() == 2 + SWAP_DATA_WORDS * ABI_WORD_BYTES * 2,
                    "invalid Swap data length");
            ByteBuffer payload;
            try {
                payload = ByteBuffer.wrap(HexFormat.of().parseHex(data, 2, data.length()));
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
            swaps.add(new Swap(hash(log, "transactionHash"), index, log.toString(), amount0, amount1));
        }
        swaps.sort(Comparator.comparingInt(Swap::logIndex));
        return List.copyOf(swaps);
    }

    private static byte[] nextWord(ByteBuffer payload) {
        byte[] word = new byte[ABI_WORD_BYTES];
        payload.get(word);
        return word;
    }
}
