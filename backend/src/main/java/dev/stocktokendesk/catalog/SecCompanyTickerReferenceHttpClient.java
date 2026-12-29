package dev.stocktokendesk.catalog;

import java.net.URI;
import org.springframework.web.service.annotation.GetExchange;
import org.springframework.http.MediaType;
import org.springframework.web.service.annotation.HttpExchange;
import reactor.core.publisher.Mono;

@HttpExchange(accept = MediaType.APPLICATION_JSON_VALUE)
interface SecCompanyTickerReferenceHttpClient {
    @GetExchange
    Mono<byte[]> companyTickers(URI endpoint);
}
