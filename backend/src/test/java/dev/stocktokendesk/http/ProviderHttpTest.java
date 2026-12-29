package dev.stocktokendesk.http;

import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.time.Duration;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.jupiter.api.Test;
import org.springframework.web.reactive.function.client.ClientResponse;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

import static org.junit.jupiter.api.Assertions.*;

class ProviderHttpTest {
    interface TestClient {
        @org.springframework.web.service.annotation.PostExchange
        Mono<byte[]> post(URI endpoint);
    }

    private static final Duration DEADLINE = Duration.ofSeconds(3);
    private static final URI ENDPOINT = URI.create("https://example.invalid/private");

    @Test
    void classifiesRateLimitsWithoutRetainingProviderBodyOrUrl() {
        WebClient.Builder builder = WebClient.builder().exchangeFunction(request -> Mono.just(
                ClientResponse.create(org.springframework.http.HttpStatus.TOO_MANY_REQUESTS).body("provider secret").build()));
        TestClient client = ProviderHttp.create(TestClient.class, builder, DEADLINE, 512);
        ProviderHttp.Failure failure = assertThrows(ProviderHttp.Failure.class,
                () -> ProviderHttp.await(client.post(ENDPOINT), DEADLINE));
        assertEquals("http_rate_limited", failure.reason());
        assertEquals(ProviderHttp.Reason.HTTP_RATE_LIMITED, failure.reasonCode());
        assertEquals("Provider HTTP status 429", failure.getMessage());
        assertNull(failure.getCause());
    }

    @Test
    void rejectsOversizedBodyBeforeReturningItToAdapter() throws IOException {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            try (exchange) {
                exchange.sendResponseHeaders(200, 513);
                exchange.getResponseBody().write(new byte[513]);
            }
        });
        server.start();
        try {
            URI uri = URI.create("http://127.0.0.1:" + server.getAddress().getPort());
            TestClient client = ProviderHttp.create(TestClient.class, WebClient.builder(), DEADLINE, 512);
            assertEquals("Provider response exceeds size limit", assertThrows(IOException.class,
                    () -> ProviderHttp.await(client.post(uri), DEADLINE)).getMessage());
        } finally {
            server.stop(0);
        }
    }

    @Test
    void cancelsPendingExchangeAtDeadline() {
        AtomicBoolean cancelled = new AtomicBoolean();
        WebClient.Builder builder = WebClient.builder().exchangeFunction(request -> Mono.<ClientResponse>never()
                .doOnCancel(() -> cancelled.set(true)));
        TestClient client = ProviderHttp.create(TestClient.class, builder, DEADLINE, 512);
        assertEquals("Provider request timed out", assertThrows(IOException.class,
                () -> ProviderHttp.await(client.post(ENDPOINT), Duration.ofMillis(20))).getMessage());
        assertTrue(cancelled.get());
    }

    @Test
    void preservesInterruptAndCancelsPendingExchange() throws InterruptedException {
        CountDownLatch subscribed = new CountDownLatch(1);
        AtomicBoolean cancelled = new AtomicBoolean();
        AtomicBoolean interrupted = new AtomicBoolean();
        WebClient.Builder builder = WebClient.builder().exchangeFunction(request -> Mono.<ClientResponse>never()
                .doOnSubscribe(subscription -> subscribed.countDown()).doOnCancel(() -> cancelled.set(true)));
        TestClient client = ProviderHttp.create(TestClient.class, builder, DEADLINE, 512);
        Thread caller = Thread.startVirtualThread(() -> {
            try {
                ProviderHttp.await(client.post(ENDPOINT), DEADLINE);
            } catch (IOException failure) {
                interrupted.set(Thread.currentThread().isInterrupted());
            }
        });
        assertTrue(subscribed.await(3, TimeUnit.SECONDS));
        caller.interrupt();
        assertTrue(caller.join(DEADLINE));
        assertTrue(interrupted.get());
        assertTrue(cancelled.get());
    }
}
