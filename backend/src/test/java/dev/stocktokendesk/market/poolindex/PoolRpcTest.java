package dev.stocktokendesk.market.poolindex;

import java.io.InputStream;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.math.BigInteger;
import java.net.InetSocketAddress;
import java.net.URI;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class PoolRpcTest {
    private static final ObjectMapper JSON = new ObjectMapper();
    private HttpServer server;
    private UniswapV3PoolRpc rpc;
    private ObjectNode fixture;
    private ObjectNode log;
    private PoolChain.Header header;
    private volatile BiConsumer<JsonNode, ObjectNode> edit = (request, reply) -> {};

    @BeforeEach
    void replayReceipt() throws IOException {
        try (InputStream input = getClass().getResourceAsStream("/market/rblx-usdg-v3-receipt.json")) {
            fixture = (ObjectNode) JSON.readTree(input);
        }
        ObjectNode block = ((ObjectNode) fixture.get("header")).deepCopy().put("timestamp", "0x6553f100");
        header = new PoolChain.Header(Long.decode(block.get("number").asText()), block.get("hash").asText(), block.get("parentHash").asText(), Long.decode(block.get("timestamp").asText()));
        log = (ObjectNode) fixture.at("/receipt/logs").valueStream()
                .filter(item -> fixture.get("logIndex").equals(item.get("logIndex"))).findFirst().orElseThrow();
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            try (exchange) {
                JsonNode request = JSON.readTree(exchange.getRequestBody());
                ObjectNode reply = JSON.createObjectNode().put("jsonrpc", "2.0");
                reply.set("id", request.get("id"));
                JsonNode params = request.get("params");
                switch (request.get("method").asText()) {
                    case "eth_chainId" -> reply.put("result", "0x1237");
                    case "eth_getBlockByNumber" -> {
                        if (params.equals(JSON.createArrayNode().add(block.get("number")).add(false))) reply.set("result", block);
                    }
                    case "eth_getLogs" -> {
                        ObjectNode filter = JSON.createObjectNode().put("blockHash", header.hash()).put("address", fixture.get("pool").asText());
                        filter.putArray("topics").add(log.at("/topics/0"));
                        if (params.equals(JSON.createArrayNode().add(filter))) reply.putArray("result").add(log.deepCopy());
                    }
                }
                edit.accept(request, reply);
                byte[] response = JSON.writeValueAsBytes(reply);
                exchange.sendResponseHeaders(200, response.length);
                exchange.getResponseBody().write(response);
            }
        });
        server.start();
        rpc = new UniswapV3PoolRpc(URI.create("http://127.0.0.1:" + server.getAddress().getPort()));
    }

    @AfterEach
    void stop() {
        server.stop(0);
    }

    @Test
    void decodesSignedPoolAmountsFromVerifiedReceipt() throws IOException {
        assertEquals(header, rpc.header(header.height()));
        assertEquals(1700000000L, rpc.header(header.height()).timestamp());
        List<PoolChain.Swap> swaps = rpc.swaps(header);
        assertEquals(1, swaps.size());
        PoolChain.Swap swap = swaps.getFirst();
        assertEquals(fixture.at("/receipt/transactionHash").asText(), swap.transactionHash());
        assertEquals(4, swap.logIndex());
        assertEquals(log, JSON.readTree(swap.rawLog()));
        assertEquals(new BigInteger("131903818"), swap.amount0());
        assertEquals(new BigInteger("-2027978349986275726"), swap.amount1());
    }

    @Test
    void scopesBothTheRequestAndReturnedLogsToTheSelectedPool() throws IOException {
        IndexedPool second = new IndexedPool(4663, "0x" + "ab".repeat(20));
        URI endpoint = URI.create("http://127.0.0.1:" + server.getAddress().getPort());
        UniswapV3PoolRpc secondRpc = new UniswapV3PoolRpc(endpoint, second);
        edit = (request, reply) -> {
            if (request.path("method").asText().equals("eth_getLogs") &&
                    second.address().equals(request.at("/params/0/address").asText())) {
                reply.putArray("result").add(log.deepCopy().put("address", second.address()));
            }
        };
        assertEquals(second.address(), JSON.readTree(secondRpc.swaps(header).getFirst().rawLog()).path("address").asText());
        onMethod("eth_getLogs", reply -> reply.putArray("result").add(log));
        assertThrows(IOException.class, () -> secondRpc.swaps(header));
    }

    @Test
    void emptyBlockRequiresSuccessfulArrayResponse() throws IOException {
        onMethod("eth_getLogs", reply -> reply.putArray("result"));
        assertEquals(List.of(), rpc.swaps(header));
        onMethod("eth_getLogs", reply -> reply.putNull("result"));
        assertThrows(IOException.class, () -> rpc.swaps(header));
        onMethod("eth_getLogs", reply -> reply.putObject("error").put("code", -32602));
        assertThrows(IOException.class, () -> rpc.swaps(header));
    }

    @Test
    void rejectsWrongChainHeightAndEnvelope() {
        onMethod("eth_chainId", reply -> reply.put("result", "0x1"));
        assertThrows(IOException.class, () -> rpc.header(header.height()));
        assertThrows(IOException.class, () -> rpc.swaps(header));
        onMethod("eth_getBlockByNumber", reply -> ((ObjectNode) reply.get("result")).put("number", "0x1"));
        assertThrows(IOException.class, () -> rpc.header(header.height()));
        onMethod("eth_getLogs", reply -> reply.put("id", "1"));
        assertThrows(IOException.class, () -> rpc.swaps(header));
    }

    @Test
    void rejectsForeignRemovedMalformedOrDuplicateLogs() {
        List<Consumer<ObjectNode>> corruptions = List.of(
                item -> item.put("blockHash", header.parentHash()), item -> item.put("blockNumber", "0x0"),
                item -> item.put("address", fixture.at("/tokens/0/address").asText()), item -> item.put("removed", true),
                item -> item.put("logIndex", "0x04"), item -> item.put("logIndex", "0x80000000"),
                item -> item.put("transactionHash", "0x0"), item -> item.put("data", "0x"),
                item -> item.put("data", item.get("data").asText().substring(0, 258) + "0".repeat(56) + "00800000"),
                item -> ((ArrayNode) item.get("topics")).remove(0),
                item -> ((ArrayNode) item.get("topics")).set(0, item.get("blockHash")),
                item -> ((ArrayNode) item.get("topics")).set(1, item.get("blockHash")));
        for (Consumer<ObjectNode> corrupt : corruptions) {
            onMethod("eth_getLogs", reply -> corrupt.accept((ObjectNode) reply.at("/result/0")));
            assertThrows(IOException.class, () -> rpc.swaps(header));
        }
        onMethod("eth_getLogs", reply -> ((ArrayNode) reply.get("result")).add(log));
        assertThrows(IOException.class, () -> rpc.swaps(header));
    }

    private void onMethod(String method, Consumer<ObjectNode> action) {
        edit = (request, reply) -> {
            if (method.equals(request.get("method").asText())) action.accept(reply);
        };
    }
}
