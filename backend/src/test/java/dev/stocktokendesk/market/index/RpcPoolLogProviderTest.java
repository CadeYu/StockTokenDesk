package dev.stocktokendesk.market.index;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sun.net.httpserver.HttpServer;
import dev.stocktokendesk.market.quote.UniswapProtocol;
import dev.stocktokendesk.market.rpc.MarketRpc;
import java.io.IOException;
import java.io.OutputStream;
import java.math.BigInteger;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;

class RpcPoolLogProviderTest {
    private static final String POOL = "0x" + "2".repeat(40);
    private static final String TOKEN = "0x" + "1".repeat(40);
    private static final String TX = "0x" + "4".repeat(64);
    private static final String BLOCK = "0x" + "5".repeat(64);

    @Test
    void buildsAValidatedV3LogFilter() throws Exception {
        String response = "[{\"address\":\"" + POOL + "\",\"removed\":false,"
                + "\"topics\":[\"" + UniswapV3SwapLogDecoder.SWAP_TOPIC + "\",\"0x" + "0".repeat(64)
                + "\",\"0x" + "0".repeat(64) + "\"],\"transactionHash\":\"" + TX
                + "\",\"logIndex\":\"0x7\",\"blockNumber\":\"0x63\",\"blockHash\":\"" + BLOCK
                + "\",\"data\":\"" + words("1", "2", "3", "4", "5") + "\"}]";
        AtomicReference<String> request = new AtomicReference<>();
        HttpServer server = server("{\"jsonrpc\":\"2.0\",\"id\":1,\"result\":" + response + "}", request);
        try {
            PoolLogProvider provider = new RpcPoolLogProvider(new MarketRpc(URI.create(endpoint(server))));
            List<RawPoolLog> logs = provider.logs(new PoolLogQuery(4663, PoolProtocol.V3, POOL, TOKEN, false, 90, 99));

            assertEquals(1, logs.size());
            assertEquals(99, logs.getFirst().blockNumber());
            assertTrue(request.get().contains("\"fromBlock\":\"0x5a\""));
            assertTrue(request.get().contains("\"toBlock\":\"0x63\""));
            assertTrue(request.get().contains(UniswapV3SwapLogDecoder.SWAP_TOPIC));
        } finally {
            server.stop(0);
        }
    }

    @Test
    void scopesV4RequestsToManagerAndPoolAndRejectsAnotherPool() throws Exception {
        String poolId = "0x" + "3".repeat(64);
        String manager = UniswapProtocol.V4.poolManagerAddress();
        String response = """
                {"jsonrpc":"2.0","id":1,"result":[{"address":"%s","removed":false,
                "topics":["%s","%s","%s"],"transactionHash":"%s","logIndex":"0x7",
                "blockNumber":"0x63","blockHash":"%s","data":"%s"}]}
                """.formatted(manager, UniswapV4SwapLogDecoder.SWAP_TOPIC, BLOCK, TX, TX, BLOCK,
                        words("1", "2", "3", "4", "5", "6"));
        AtomicReference<String> request = new AtomicReference<>();
        HttpServer server = server(response, request);
        try {
            PoolLogProvider provider = new RpcPoolLogProvider(new MarketRpc(URI.create(endpoint(server))));
            PoolLogQuery query = new PoolLogQuery(4663, PoolProtocol.V4, poolId, TOKEN, true, 90, 99);
            IOException failure = assertThrows(IOException.class, () -> provider.logs(query));
            assertEquals("unexpected v4 pool id", failure.getMessage());
            assertEquals(manager, MarketRpc.JSON.readTree(request.get()).at("/params/0/address").asText());
            assertEquals(poolId, MarketRpc.JSON.readTree(request.get()).at("/params/0/topics/1").asText());
        } finally {
            server.stop(0);
        }
    }

    private static HttpServer server(String response, AtomicReference<String> request) throws Exception {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            request.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            byte[] body = response.getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(200, body.length);
            try (OutputStream output = exchange.getResponseBody()) {
                output.write(body);
            }
        });
        server.start();
        return server;
    }

    private static String endpoint(HttpServer server) {
        return "http://127.0.0.1:" + server.getAddress().getPort() + "/";
    }

    private static String words(String... values) {
        StringBuilder result = new StringBuilder("0x");
        for (String value : values) {
            result.append(String.format("%064x", new BigInteger(value)));
        }
        return result.toString();
    }
}
