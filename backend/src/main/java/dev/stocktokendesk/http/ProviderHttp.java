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

    public enum Reason {
        HTTP_ACCESS_DENIED("http_access_denied"),
        HTTP_RATE_LIMITED("http_rate_limited"),
        HTTP_SERVER_ERROR("http_server_error"),
        HTTP_STATUS("http_status"),
        EMPTY_RESPONSE("empty_response"),
        INTERRUPTED("interrupted"),
        TIMEOUT("timeout"),
        RESPONSE_TOO_LARGE("response_too_large"),
        TRANSPORT("transport");

        private final String code;

        Reason(String code) {
            this.code = code;
        }

        public String code() {
            return code;
        }
    }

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
        HttpStatus httpStatus = HttpStatus.resolve(status);
        Reason reason = httpStatus == null ? Reason.HTTP_STATUS : reason(httpStatus);
        return new Failure(reason, ProviderHttpMessages.httpStatus(status), status);
    }

    private static Reason reason(HttpStatus status) {
        return switch (status) {
            case UNAUTHORIZED, FORBIDDEN -> Reason.HTTP_ACCESS_DENIED;
            case TOO_MANY_REQUESTS -> Reason.HTTP_RATE_LIMITED;
            default -> status.is5xxServerError() ? Reason.HTTP_SERVER_ERROR : Reason.HTTP_STATUS;
        };
    }

    public static byte[] await(Mono<byte[]> exchange, Duration deadline) throws IOException {
        CompletableFuture<byte[]> response = exchange
                .switchIfEmpty(Mono.error(new Failure(Reason.EMPTY_RESPONSE, ProviderHttpMessages.EMPTY_RESPONSE)))
                .toFuture();
        try {
            return response.get(deadline.toNanos(), TimeUnit.NANOSECONDS);
        } catch (InterruptedException interrupted) {
            response.cancel(true);
            Thread.currentThread().interrupt();
            throw new Failure(Reason.INTERRUPTED, ProviderHttpMessages.INTERRUPTED);
        } catch (TimeoutException timeout) {
            response.cancel(true);
            throw new Failure(Reason.TIMEOUT, ProviderHttpMessages.TIMEOUT);
        } catch (ExecutionException failed) {
            Throwable cause = failed.getCause();
            if (cause instanceof Failure providerFailure) throw providerFailure;
            if (cause instanceof DataBufferLimitException || cause.getCause() instanceof DataBufferLimitException) throw new Failure(Reason.RESPONSE_TOO_LARGE, ProviderHttpMessages.RESPONSE_TOO_LARGE);
            // Transport exceptions can contain credential-bearing provider URLs.
            throw new Failure(Reason.TRANSPORT, ProviderHttpMessages.TRANSPORT);
        }
    }

    public static final class Failure extends IOException {
        private final Reason reason;
        private final Integer statusCode;

        public String reason() { return reason.code(); }

        public Reason reasonCode() { return reason; }

        public Integer statusCode() { return statusCode; }

        private Failure(Reason reason, String message) {
            this(reason, message, null);
        }

        private Failure(Reason reason, String message, Integer statusCode) {
            super(message);
            this.reason = reason;
            this.statusCode = statusCode;
        }
    }
}
