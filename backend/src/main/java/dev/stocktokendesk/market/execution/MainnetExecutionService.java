package dev.stocktokendesk.market.execution;

import dev.stocktokendesk.api.ApiErrorCode;
import com.fasterxml.jackson.databind.JsonNode;

import dev.stocktokendesk.market.quote.V3QuoteService;
import dev.stocktokendesk.market.quote.V4QuoteService;
import dev.stocktokendesk.market.rpc.MarketRpc;

import static dev.stocktokendesk.RobinhoodChain.MAINNET_ID;

import com.fasterxml.jackson.annotation.JsonUnwrapped;
import java.io.IOException;
import java.time.Clock;
import java.util.LinkedHashMap;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import dev.stocktokendesk.api.ApiFailure;

final class MainnetExecutionService {
    private static final int MAX_ACTIVE_PLANS = 8192;

    record Policy(int ttlSeconds, int maxBlockLag) {
        Policy {
            if (ttlSeconds <= 0 || maxBlockLag < 0) throw new IllegalArgumentException("Invalid production quote policy");
        }
    }
    record Issued(String planId, @JsonUnwrapped ExecutionPlans.Plan plan) {}
    record Wallet(Integer chainId, String account) {}
    private record Active(String account, long deadline, long height, String hash) {}

    private final V3QuoteService v3;
    private final V4QuoteService v4;
    private final Policy policy;
    private final MarketRpc rpc;
    private final AccountEligibility eligibility;
    private final Clock clock;
    private final LinkedHashMap<String, Active> active = new LinkedHashMap<>();

    MainnetExecutionService(V3QuoteService v3, V4QuoteService v4, Policy policy, MarketRpc rpc,
                               AccountEligibility eligibility, Clock clock) {
        this.v3 = v3;
        this.v4 = v4;
        this.policy = policy;
        this.rpc = rpc;
        this.eligibility = eligibility;
        this.clock = clock;
    }

    Issued issue(ExecutionPlans.Request request) {
        configured();
        ExecutionPlans.Plan plan = ExecutionPlans.build(request, v3, v4, rpc, MAINNET_ID, policy.ttlSeconds(), policy.maxBlockLag());
        Active anchor = new Active(plan.account(), plan.deadline(), plan.quote().blockNumber(), plan.quote().blockHash());
        check(anchor);
        String id = UUID.randomUUID().toString();
        synchronized (active) {
            if (active.size() >= MAX_ACTIVE_PLANS) active.pollFirstEntry();
            active.put(id, anchor);
        }
        return new Issued(id, plan);
    }

    void recheck(String planId, Wallet wallet) {
        configured();
        Active anchor;
        synchronized (active) { anchor = active.get(planId); }
        if (anchor == null) throw conflict("unknown_plan");
        if (!Integer.valueOf(MAINNET_ID).equals(wallet.chainId())) throw conflict("wrong_chain");
        if (!anchor.account().equalsIgnoreCase(wallet.account())) throw conflict("account_mismatch");
        check(anchor);
    }

    private void check(Active anchor) {
        if (clock.instant().getEpochSecond() >= anchor.deadline()) throw conflict("expired");
        try {
            eligibility.require(anchor.account(), anchor.deadline());
        } catch (IOException failure) {
            throw new ApiFailure(HttpStatus.SERVICE_UNAVAILABLE, ApiErrorCode.ELIGIBILITY_UNAVAILABLE.value(), "Mainnet execution checks unavailable",
                    "eligibility.request." + MarketRpc.reason(failure), failure);
        }
        try {
            rpc.verifyChain();
        } catch (IOException failure) {
            throw unavailable("execution.chain." + MarketRpc.reason(failure), failure);
        }
        try {
            JsonNode block = block("0x" + Long.toHexString(anchor.height()));
            if (!anchor.hash().equalsIgnoreCase(MarketRpc.hash(block, "hash")) || anchor.height() != MarketRpc.quantity(block, "number", 63)) throw conflict("anchor_changed");
        } catch (IOException failure) {
            throw unavailable("execution.anchor." + MarketRpc.reason(failure), failure);
        }
        try {
            JsonNode head = block("latest");
            long height = MarketRpc.quantity(head, "number", 63);
            long timestamp = MarketRpc.quantity(head, "timestamp", 63);
            long now = clock.instant().getEpochSecond();
            long quoteTime = anchor.deadline() - policy.ttlSeconds();
            if (height < anchor.height() || height - anchor.height() > policy.maxBlockLag()) throw conflict("block_lag");
            if (height == anchor.height() && !anchor.hash().equalsIgnoreCase(MarketRpc.hash(head, "hash"))) throw conflict("head_changed");
            if (timestamp < quoteTime || timestamp > now || now - timestamp >= policy.ttlSeconds()) throw conflict("head_time");
            if (now >= anchor.deadline()) throw conflict("expired");
        } catch (IOException failure) {
            throw unavailable("execution.head." + MarketRpc.reason(failure), failure);
        }
    }

    private com.fasterxml.jackson.databind.JsonNode block(String tag) throws IOException {
        return rpc.call("eth_getBlockByNumber", MarketRpc.JSON.createArrayNode().add(tag).add(false));
    }

    boolean available() {
        return policy != null && rpc != null && eligibility != null;
    }

    private void configured() {
        if (!available()) throw unavailable("execution.policy.not_configured", null);
    }
    private static ApiFailure conflict(String reason) {
        return new ApiFailure(HttpStatus.CONFLICT, ApiErrorCode.MAINNET_PLAN_CONFLICT.value(), "Request a new mainnet plan", "execution.recheck." + reason, null);
    }
    private static ApiFailure unavailable(String diagnostic, IOException cause) {
        return new ApiFailure(HttpStatus.SERVICE_UNAVAILABLE, ApiErrorCode.EXECUTION_UNAVAILABLE.value(), "Mainnet execution checks unavailable", diagnostic, cause);
    }
}
