package dev.stocktokendesk.market.rpc;

import java.net.URI;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.service.annotation.PostExchange;
import reactor.core.publisher.Mono;

interface JsonRpcHttpClient {
    @PostExchange(contentType = MediaType.APPLICATION_JSON_VALUE, accept = MediaType.APPLICATION_JSON_VALUE)
    Mono<byte[]> exchange(URI endpoint, @RequestBody String payload);
}
