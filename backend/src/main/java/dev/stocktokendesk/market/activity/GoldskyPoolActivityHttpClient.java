package dev.stocktokendesk.market.activity;

import java.net.URI;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.service.annotation.HttpExchange;
import org.springframework.web.service.annotation.PostExchange;
import reactor.core.publisher.Mono;

@HttpExchange(accept = "application/json")
public interface GoldskyPoolActivityHttpClient {
    @PostExchange(contentType = MediaType.APPLICATION_JSON_VALUE, accept = MediaType.APPLICATION_JSON_VALUE)
    Mono<byte[]> query(URI endpoint, @RequestBody String payload);
}
