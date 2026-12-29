package dev.stocktokendesk.market.poolindex;

import dev.stocktokendesk.chain.AbiIntegerLimits;
import dev.stocktokendesk.chain.EvmAddressFormat;
import dev.stocktokendesk.chain.AbiHexFormat;
import dev.stocktokendesk.chain.BlockNumberFormat;
import dev.stocktokendesk.market.rpc.MarketRpcFields;
import dev.stocktokendesk.market.rpc.MarketRpcFormats;
import dev.stocktokendesk.market.index.UniswapV3SwapLogDecoder;
import dev.stocktokendesk.market.rpc.MarketRpcMethods;

import com.fasterxml.jackson.databind.node.ObjectNode;

import dev.stocktokendesk.market.rpc.MarketRpc;
import dev.stocktokendesk.market.rpc.MarketRpcLimits;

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
    private static final int SWAP_TOPIC_COUNT = 3;
    private static final int SWAP_TOPIC_POSITION = 0;
    private static final int FIRST_INDEXED_TOPIC_POSITION = 1;
    private static final int SQRT_PRICE_BITS = AbiIntegerLimits.UINT160_BITS;
    private static final int LIQUIDITY_BITS = AbiIntegerLimits.UINT128_BITS;
    private static final int SIGNED_TICK_BITS = AbiIntegerLimits.INT24_BITS;
    private static final int SWAP_DATA_WORDS = 5;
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
        require(BlockNumberFormat.isValid(height), "negative block height");
        rpc.verifyChain();
        JsonNode result = rpc.call(RPC_GET_BLOCK_METHOD, JSON.createArrayNode().add(quantityHex(height)).add(false));
        require(quantity(result, MarketRpcFields.BLOCK_HEADER_NUMBER, MarketRpcLimits.BLOCK_NUMBER_MAX_BITS) == height, "unexpected block number");
        return new Header(height, hash(result, MarketRpcFields.BLOCK_HEADER_HASH), hash(result, MarketRpcFields.BLOCK_PARENT_HASH), quantity(result, MarketRpcFields.BLOCK_TIMESTAMP, MarketRpcLimits.BLOCK_NUMBER_MAX_BITS));
    }

    @Override
    public List<Swap> swaps(Header block) throws IOException {
        rpc.verifyChain();
        ObjectNode filter = JSON.createObjectNode().put(MarketRpcFields.BLOCK_HASH, block.hash()).put(MarketRpcFields.ADDRESS, pool.address());
        filter.putArray(MarketRpcFields.TOPICS).add(UniswapV3SwapLogDecoder.SWAP_TOPIC);
        JsonNode logs = rpc.call(RPC_GET_LOGS_METHOD, JSON.createArrayNode().add(filter));
        require(logs.isArray(), "expected log array");
        ArrayList<PoolChain.Swap> swaps = new ArrayList<Swap>();
        HashSet<Integer> indices = new HashSet<Integer>();
        for (JsonNode log : logs) {
            require(pool.address().equalsIgnoreCase(log.path(MarketRpcFields.ADDRESS).textValue()), "unexpected pool");
            require(hash(log, MarketRpcFields.BLOCK_HASH).equalsIgnoreCase(block.hash())
                    && quantity(log, MarketRpcFields.BLOCK_NUMBER, MarketRpcLimits.BLOCK_NUMBER_MAX_BITS) == block.height(), "unexpected log block");
            require(log.path(MarketRpcFields.REMOVED).isBoolean() && !log.get(MarketRpcFields.REMOVED).booleanValue(), "missing or removed log");
            quantity(log, MarketRpcFields.TRANSACTION_INDEX, MarketRpcLimits.LOG_INDEX_MAX_BITS);
            int index = (int) quantity(log, MarketRpcFields.LOG_INDEX, MarketRpcLimits.LOG_INDEX_MAX_BITS);
            require(indices.add(index), "duplicate block log index");
            JsonNode topics = log.path(MarketRpcFields.TOPICS);
            require(topics.isArray() && topics.size() == SWAP_TOPIC_COUNT
                    && UniswapV3SwapLogDecoder.SWAP_TOPIC.equalsIgnoreCase(topics.get(SWAP_TOPIC_POSITION).textValue()), "unexpected Swap topics");
            for (int i = FIRST_INDEXED_TOPIC_POSITION; i < topics.size(); i++) {
                require(MarketRpcFormats.INDEXED_ADDRESS_TOPIC.matcher(topics.get(i).asText()).matches(), "invalid indexed address");
            }
            String data = log.path(MarketRpcFields.DATA).asText();
            require(data.startsWith(EvmAddressFormat.PREFIX)
                    && data.length() == AbiHexFormat.HEX_PREFIX_LENGTH + SWAP_DATA_WORDS * AbiHexFormat.WORD_BYTES * AbiHexFormat.BYTE_HEX_LENGTH,
                    "invalid Swap data length");
            ByteBuffer payload;
            try {
                payload = ByteBuffer.wrap(HexFormat.of().parseHex(data, AbiHexFormat.HEX_PREFIX_LENGTH, data.length()));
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
            swaps.add(new Swap(hash(log, MarketRpcFields.TRANSACTION_HASH), index, log.toString(), amount0, amount1));
        }
        swaps.sort(Comparator.comparingInt(Swap::logIndex));
        return List.copyOf(swaps);
    }

    private static byte[] nextWord(ByteBuffer payload) {
        byte[] word = new byte[AbiHexFormat.WORD_BYTES];
        payload.get(word);
        return word;
    }

    private static String quantityHex(long value) {
        return EvmAddressFormat.PREFIX + Long.toHexString(value);
    }
}
