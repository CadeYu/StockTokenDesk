package dev.stocktokendesk.market.range;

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
    ResponseEntity<RangeAnalysisService.Report> analyze(@PathVariable("chainId") int chainId, @PathVariable("pool") String pool,
            @RequestParam("fromBlock") long from, @RequestParam("toBlock") long to,
            @RequestParam("lower") String lower, @RequestParam("upper") String upper) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(service.analyze(chainId, pool, from, to, lower, upper));
    }

    @GetMapping("/api/chains/{chainId}/v3/pools/{pool}/range-analysis/time")
    ResponseEntity<RangeAnalysisService.TimeReport> analyzeTime(@PathVariable("chainId") int chainId, @PathVariable("pool") String pool,
            @RequestParam("fromTime") String fromTime, @RequestParam("toTime") String toTime,
            @RequestParam("lower") String lower, @RequestParam("upper") String upper) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(service.analyzeTime(chainId, pool, fromTime, toTime, lower, upper));
    }
}
