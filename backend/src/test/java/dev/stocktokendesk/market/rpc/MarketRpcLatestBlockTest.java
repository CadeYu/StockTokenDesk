package dev.stocktokendesk.market.rpc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class MarketRpcLatestBlockTest {
    @Test
    void buildsBlockRequestsWithoutExpandingTransactions() {
        assertEquals("0x1234", MarketRpc.blockByNumberParams("0x1234").get(0).asText());
        assertFalse(MarketRpc.blockByNumberParams("0x1234").get(1).asBoolean());
    }

    @Test
    void readsBlockTimestampsFromOneJsonRpcBatch() throws Exception {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            String response = "[{\"jsonrpc\":\"2.0\",\"id\":1,\"result\":{\"timestamp\":\"0x"
                    + Long.toHexString(Instant.parse("2026-12-29T12:34:56Z").getEpochSecond())
                    + "\"}},{\"jsonrpc\":\"2.0\",\"id\":2,\"result\":{\"timestamp\":\"0x"
                    + Long.toHexString(Instant.parse("2026-12-29T12:35:56Z").getEpochSecond())
                    + "\"}}]";
            byte[] body = response.getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(200, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        server.start();
        try {
            MarketRpc rpc = new MarketRpc(URI.create("http://127.0.0.1:" + server.getAddress().getPort()));

            Map<Long, Instant> timestamps = rpc.blockTimestamps(List.of(10L, 11L));
            assertEquals(Instant.parse("2026-12-29T12:34:56Z"), timestamps.get(10L));
            assertEquals(Instant.parse("2026-12-29T12:35:56Z"), timestamps.get(11L));
        } finally {
            server.stop(0);
        }
    }

    @Test
    void readsTheLatestBlockTimestampFromTheChainHead() throws Exception {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            String request = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            String response = request.contains("eth_getBlockByNumber")
                    ? "{\"jsonrpc\":\"2.0\",\"id\":1,\"result\":{\"timestamp\":\"0x"
                            + Long.toHexString(Instant.parse("2026-12-29T12:34:56Z").getEpochSecond())
                            + "\"}}"
                    : "{\"jsonrpc\":\"2.0\",\"id\":1,\"result\":\"0x1234\"}";
            byte[] body = response.getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(200, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        server.start();
        try {
            MarketRpc rpc = new MarketRpc(URI.create("http://127.0.0.1:" + server.getAddress().getPort()));

            assertEquals(Instant.parse("2026-12-29T12:34:56Z"), rpc.latestBlockTimestamp());
        } finally {
            server.stop(0);
        }
    }
}
