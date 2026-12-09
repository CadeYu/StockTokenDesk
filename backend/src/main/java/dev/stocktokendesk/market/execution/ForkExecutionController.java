package dev.stocktokendesk.market.execution;

import java.io.IOException;
import org.springframework.context.annotation.Profile;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@Profile(MarketTradingConfiguration.FORK_PROFILE)
public final class ForkExecutionController {
    private final ForkExecutionService execution;

    ForkExecutionController(ForkExecutionService execution) {
        this.execution = execution;
    }

    @PostMapping("/api/local-fork/execution-plans")
    ResponseEntity<ExecutionPlans.Plan> plan(@RequestBody ExecutionPlans.Request request) throws IOException {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(execution.plan(request));
    }
}
