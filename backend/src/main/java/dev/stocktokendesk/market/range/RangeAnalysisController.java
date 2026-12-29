package dev.stocktokendesk.market.range;

import dev.stocktokendesk.api.ApiParameterNames;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
final class RangeAnalysisController {
    private final RangeAnalysisService service;

    RangeAnalysisController(RangeAnalysisService service) {
        this.service = service;
    }

    @GetMapping("/api/chains/{chainId}/v3/pools/{pool}/range-analysis")
    ResponseEntity<RangeAnalysisService.Report> analyze(@PathVariable(ApiParameterNames.CHAIN_ID) int chainId, @PathVariable(ApiParameterNames.POOL) String pool,
            @RequestParam(ApiParameterNames.FROM_BLOCK) long from, @RequestParam(ApiParameterNames.TO_BLOCK) long to,
            @RequestParam(ApiParameterNames.LOWER) String lower, @RequestParam(ApiParameterNames.UPPER) String upper) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(service.analyze(chainId, pool, from, to, lower, upper));
    }

    @GetMapping("/api/chains/{chainId}/v3/pools/{pool}/range-analysis/time")
    ResponseEntity<RangeAnalysisService.TimeReport> analyzeTime(@PathVariable(ApiParameterNames.CHAIN_ID) int chainId, @PathVariable(ApiParameterNames.POOL) String pool,
            @RequestParam(ApiParameterNames.FROM_TIME) String fromTime, @RequestParam(ApiParameterNames.TO_TIME) String toTime,
            @RequestParam(ApiParameterNames.LOWER) String lower, @RequestParam(ApiParameterNames.UPPER) String upper) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(service.analyzeTime(chainId, pool, fromTime, toTime, lower, upper));
    }
}
