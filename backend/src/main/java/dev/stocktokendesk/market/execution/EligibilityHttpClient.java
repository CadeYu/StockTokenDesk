package dev.stocktokendesk.market.execution;

import java.net.URI;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.service.annotation.PostExchange;
import reactor.core.publisher.Mono;

interface EligibilityHttpClient {
    @PostExchange(contentType = MediaType.APPLICATION_JSON_VALUE, accept = MediaType.APPLICATION_JSON_VALUE, headers = "Cache-Control=no-store")
    Mono<byte[]> check(URI endpoint, @RequestBody String payload);
}
