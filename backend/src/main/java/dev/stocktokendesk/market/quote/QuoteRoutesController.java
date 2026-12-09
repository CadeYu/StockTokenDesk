package dev.stocktokendesk.market.quote;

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
    QuoteRoutesService.Routes routes(@PathVariable("chainId") int chainId, @PathVariable("address") String address) {
        return routeBook.routes(chainId, address);
    }
}
