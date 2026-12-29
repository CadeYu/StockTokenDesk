package dev.stocktokendesk.market.execution;

import dev.stocktokendesk.api.ApiParameterNames;
import org.springframework.context.annotation.Profile;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@Profile(MarketTradingConfiguration.MAINNET_EXECUTION_PROFILE)
@RequestMapping("/api/mainnet/execution-plans")
public final class MainnetExecutionController {
    private final MainnetExecutionService execution;

    MainnetExecutionController(MainnetExecutionService execution) {
        this.execution = execution;
    }

    @PostMapping
    ResponseEntity<MainnetExecutionService.Issued> issue(@RequestBody ExecutionPlans.Request request) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(execution.issue(request));
    }

    @PostMapping("/{planId}/recheck")
    ResponseEntity<Void> recheck(@PathVariable(ApiParameterNames.PLAN_ID) String planId, @RequestBody MainnetExecutionService.Wallet wallet) {
        execution.recheck(planId, wallet);
        return ResponseEntity.noContent().cacheControl(CacheControl.noStore()).build();
    }
}
