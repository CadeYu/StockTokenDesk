package dev.stocktokendesk.market.quote;

import dev.stocktokendesk.api.ApiParameterNames;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

@RestController
public final class QuoteRoutesController {
    private final QuoteRoutesService routeBook;

    QuoteRoutesController(QuoteRoutesService routeBook) {
        this.routeBook = routeBook;
    }

    @GetMapping("/api/chains/{chainId}/tokens/{address}/quote-routes")
    QuoteRoutesService.Routes routes(@PathVariable(ApiParameterNames.CHAIN_ID) int chainId, @PathVariable(ApiParameterNames.ADDRESS) String address) {
        return routeBook.routes(chainId, address);
    }
}
