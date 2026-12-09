package dev.stocktokendesk.market.execution;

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
import org.springframework.web.server.ResponseStatusException;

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
        try {
            ExecutionPlans.Plan plan = ExecutionPlans.build(request, v3, v4, rpc, MAINNET_ID, policy.ttlSeconds(), policy.maxBlockLag());
            Active anchor = new Active(plan.account(), plan.deadline(), plan.quote().blockNumber(), plan.quote().blockHash());
            check(anchor);
            String id = UUID.randomUUID().toString();
            synchronized (active) {
                if (active.size() >= MAX_ACTIVE_PLANS) active.pollFirstEntry();
                active.put(id, anchor);
            }
            return new Issued(id, plan);
        } catch (IOException failure) {
            throw unavailable();
        }
    }

    void recheck(String planId, Wallet wallet) {
        configured();
        Active anchor;
        synchronized (active) { anchor = active.get(planId); }
        if (anchor == null || !Integer.valueOf(MAINNET_ID).equals(wallet.chainId()) || !anchor.account().equalsIgnoreCase(wallet.account())) {
            throw conflict();
        }
        try {
            check(anchor);
        } catch (IOException failure) {
            throw unavailable();
        }
    }

    private void check(Active anchor) throws IOException {
        if (clock.instant().getEpochSecond() >= anchor.deadline()) throw conflict();
        eligibility.require(anchor.account(), anchor.deadline());
        rpc.verifyChain();
        JsonNode block = block("0x" + Long.toHexString(anchor.height()));
        if (!anchor.hash().equalsIgnoreCase(MarketRpc.hash(block, "hash")) || anchor.height() != MarketRpc.quantity(block, "number", 63)) throw conflict();
        JsonNode head = block("latest");
        long height = MarketRpc.quantity(head, "number", 63);
        long timestamp = MarketRpc.quantity(head, "timestamp", 63);
        long now = clock.instant().getEpochSecond();
        long quoteTime = anchor.deadline() - policy.ttlSeconds();
        if (height < anchor.height() || height - anchor.height() > policy.maxBlockLag()
                || (height == anchor.height() && !anchor.hash().equalsIgnoreCase(MarketRpc.hash(head, "hash")))
                || timestamp < quoteTime || timestamp > now || now - timestamp >= policy.ttlSeconds()
                || now >= anchor.deadline()) throw conflict();
    }

    private com.fasterxml.jackson.databind.JsonNode block(String tag) throws IOException {
        return rpc.call("eth_getBlockByNumber", MarketRpc.JSON.createArrayNode().add(tag).add(false));
    }

    boolean available() {
        return policy != null && rpc != null && eligibility != null;
    }

    private void configured() {
        if (!available()) throw unavailable();
    }
    private static ResponseStatusException conflict() {
        return new ResponseStatusException(HttpStatus.CONFLICT, "Request a new mainnet plan");
    }
    private static ResponseStatusException unavailable() {
        return new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Mainnet execution checks unavailable");
    }
}
