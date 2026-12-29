package dev.stocktokendesk.market.quote;

import dev.stocktokendesk.api.ApiParameterNames;
import dev.stocktokendesk.market.quote.QuoteTerms.Direction;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
public final class V4QuoteController {
    private final V4QuoteService quotes;

    V4QuoteController(V4QuoteService quotes) {
        this.quotes = quotes;
    }

    @GetMapping("/api/chains/{chainId}/v4/pools/{pool}/quote")
    public ResponseEntity<V4QuoteService.Quote> quote(@PathVariable(ApiParameterNames.CHAIN_ID) int chainId, @PathVariable(ApiParameterNames.POOL) String pool,
                                       @RequestParam(ApiParameterNames.DIRECTION) Direction direction,
                                       @RequestParam(ApiParameterNames.AMOUNT_IN_RAW) String amountInRaw,
                                       @RequestParam(ApiParameterNames.SLIPPAGE_BPS) int slippageBps) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(quotes.quote(chainId, pool, direction, amountInRaw, slippageBps));
    }
}
