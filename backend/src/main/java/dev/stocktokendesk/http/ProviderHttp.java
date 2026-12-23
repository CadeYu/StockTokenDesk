package dev.stocktokendesk.http;

import io.netty.channel.ChannelOption;
import java.io.IOException;
import java.time.Duration;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import org.springframework.core.io.buffer.DataBufferLimitException;
import org.springframework.http.HttpStatus;
import org.springframework.web.reactive.function.client.support.WebClientAdapter;
import org.springframework.web.service.invoker.HttpServiceProxyFactory;
import org.springframework.http.client.reactive.ReactorClientHttpConnector;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;
import reactor.netty.http.client.HttpClient;

public final class ProviderHttp {
    private ProviderHttp() {}

    public static <T> T create(Class<T> contract, WebClient.Builder builder, Duration connectTimeout, int maxBytes) {
        HttpClient transport = HttpClient.create().disableRetry(true)
                .option(ChannelOption.CONNECT_TIMEOUT_MILLIS, Math.toIntExact(connectTimeout.toMillis()));

        WebClient client = builder.clone().clientConnector(new ReactorClientHttpConnector(transport))
                .defaultStatusHandler(status -> status.value() != HttpStatus.OK.value(),
                        reply -> Mono.just(statusFailure(reply.statusCode().value())))
                .codecs(codecs -> codecs.defaultCodecs().maxInMemorySize(maxBytes)).build();

        return HttpServiceProxyFactory.builderFor(WebClientAdapter.create(client)).build().createClient(contract);
    }

    private static Failure statusFailure(int status) {
        String reason = switch (status) {
            case 401, 403 -> "http_access_denied";
            case 429 -> "http_rate_limited";
            default -> status >= 500 ? "http_server_error" : "http_status";
        };
        return new Failure(reason, "Provider HTTP status " + status, status);
    }

    public static byte[] await(Mono<byte[]> exchange, Duration deadline) throws IOException {
        CompletableFuture<byte[]> response = exchange
                .switchIfEmpty(Mono.error(new Failure("empty_response", "Empty provider response")))
                .toFuture();
        try {
            return response.get(deadline.toNanos(), TimeUnit.NANOSECONDS);
        } catch (InterruptedException interrupted) {
            response.cancel(true);
            Thread.currentThread().interrupt();
            throw new Failure("interrupted", "Provider request interrupted");
        } catch (TimeoutException timeout) {
            response.cancel(true);
            throw new Failure("timeout", "Provider request timed out");
        } catch (ExecutionException failed) {
            Throwable cause = failed.getCause();
            if (cause instanceof Failure providerFailure) throw providerFailure;
            if (cause instanceof DataBufferLimitException || cause.getCause() instanceof DataBufferLimitException) throw new Failure("response_too_large", "Provider response exceeds size limit");
            // Transport exceptions can contain credential-bearing provider URLs.
            throw new Failure("transport", "Provider transport failure");
        }
    }

    public static final class Failure extends IOException {
        private final String reason;
        private final Integer statusCode;

        public String reason() { return reason; }

        public Integer statusCode() { return statusCode; }

        private Failure(String reason, String message) {
            this(reason, message, null);
        }

        private Failure(String reason, String message, Integer statusCode) {
            super(message);
            this.reason = reason;
            this.statusCode = statusCode;
        }
    }
}
