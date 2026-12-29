package dev.stocktokendesk.market.event;

import dev.stocktokendesk.api.ApiParameterNames;
import dev.stocktokendesk.api.ApiMessages;
import dev.stocktokendesk.chain.ChainIdFormat;

import dev.stocktokendesk.market.MarketIdentity;
import java.sql.SQLException;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
final class MarketEventController {
    private final MarketEventService service;

    MarketEventController(MarketEventService service) {
        this.service = service;
    }

    @GetMapping("/api/chains/{chainId}/tokens/{address}/events")
    List<MarketEventService.Event> events(@PathVariable(ApiParameterNames.CHAIN_ID) int chainId, @PathVariable(ApiParameterNames.ADDRESS) String address) throws SQLException {
        if (!ChainIdFormat.isValid(chainId) || !MarketIdentity.isTokenAddress(address)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, ApiMessages.INVALID_TOKEN_IDENTITY);
        }
        return service.find(chainId, address);
    }
}
