package dev.stocktokendesk.market.activity;

import dev.stocktokendesk.api.ApiParameterNames;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
final class PoolActivityController {
    private final PoolActivityService service;

    PoolActivityController(PoolActivityService service) {
        this.service = service;
    }

    @GetMapping("/api/chains/{chainId}/tokens/{address}/pool-activity")
    PoolActivitySnapshot.Window window(@PathVariable(ApiParameterNames.CHAIN_ID) int chainId, @PathVariable(ApiParameterNames.ADDRESS) String address,
            @RequestParam(name = ApiParameterNames.WINDOW, defaultValue = PoolActivityDefaults.DEFAULT_WINDOW_LABEL) String window) {
        return service.window(chainId, address, window);
    }
}
