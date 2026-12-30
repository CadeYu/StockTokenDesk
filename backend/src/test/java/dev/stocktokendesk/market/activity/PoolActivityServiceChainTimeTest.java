package dev.stocktokendesk.market.activity;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.sun.net.httpserver.HttpServer;
import dev.stocktokendesk.market.index.PoolActivityRepository;
import dev.stocktokendesk.market.index.PoolChainHeadCache;
import dev.stocktokendesk.market.rpc.MarketRpc;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class PoolActivityServiceChainTimeTest {
    private static final Instant CHAIN_TIME = Instant.parse("2026-12-29T12:34:56Z");

    @Test
    void usesTheLatestChainBlockTimeAsTheActivityWindowEnd() throws Exception {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            String request = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            String response = request.contains("eth_getBlockByNumber")
                    ? "{\"jsonrpc\":\"2.0\",\"id\":1,\"result\":{\"timestamp\":\"0x"
                            + Long.toHexString(CHAIN_TIME.getEpochSecond()) + "\"}}"
                    : "{\"jsonrpc\":\"2.0\",\"id\":1,\"result\":\"0x1\"}";
            byte[] body = response.getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(200, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        server.start();
        try {
            MarketRpc rpc = new MarketRpc(URI.create("http://127.0.0.1:" + server.getAddress().getPort()));
            PoolChainHeadCache chainHead = new PoolChainHeadCache(rpc);
            chainHead.refresh();
            PoolActivityService service = new PoolActivityService(new EmptyRepository(), Optional.of(chainHead),
                    Clock.fixed(Instant.EPOCH, ZoneOffset.UTC));

            PoolActivitySnapshot.Window snapshot = service.window(4663,
                    "0xf0c4bf4c582cb3836e98394b1d4e7b7281101be8", "24h");

            assertEquals(CHAIN_TIME.truncatedTo(java.time.temporal.ChronoUnit.HOURS), Instant.parse(snapshot.endTime()));
            assertEquals(CHAIN_TIME.truncatedTo(java.time.temporal.ChronoUnit.HOURS)
                    .minus(PoolActivityWindow.DAY.duration()), Instant.parse(snapshot.startTime()));
        } finally {
            server.stop(0);
        }
    }

    private static final class EmptyRepository implements PoolActivityRepository {
        @Override
        public List<PoolSwapObservation> findSwaps(int chainId, String tokenAddress, List<String> poolIds,
                Instant startTime, Instant endTime) {
            return List.of();
        }

        @Override
        public List<PoolHourObservation> findHours(int chainId, String tokenAddress, List<String> poolIds,
                Instant startTime, Instant endTime) {
            return List.of();
        }

        @Override
        public List<PoolCheckpointObservation> findCheckpoints(int chainId, List<String> poolIds) {
            return List.of();
        }

        @Override
        public List<RecentCoverageObservation> findRecentCoverage(int chainId, List<String> poolIds,
                Instant windowStart, Instant windowEnd) {
            return List.of();
        }
    }
}
