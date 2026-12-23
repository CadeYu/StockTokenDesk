package dev.stocktokendesk.catalog;

import java.net.URI;
import org.springframework.web.service.annotation.GetExchange;
import org.springframework.web.service.annotation.HttpExchange;
import reactor.core.publisher.Mono;

@HttpExchange(accept = "application/json")
interface SecCompanyFactsHttpClient {
    @GetExchange
    Mono<byte[]> companyFacts(URI endpoint);
}
