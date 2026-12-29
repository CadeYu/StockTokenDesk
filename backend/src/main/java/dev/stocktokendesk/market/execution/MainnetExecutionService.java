package dev.stocktokendesk.market.execution;

import dev.stocktokendesk.chain.EvmAddressFormat;
import dev.stocktokendesk.market.rpc.MarketRpcFields;
import dev.stocktokendesk.market.rpc.MarketRpcMethods;

import dev.stocktokendesk.api.ApiErrorCode;
import com.fasterxml.jackson.databind.JsonNode;

import dev.stocktokendesk.market.quote.V3QuoteService;
import dev.stocktokendesk.market.quote.V4QuoteService;
import dev.stocktokendesk.market.quote.QuoteServiceRegistry;
import dev.stocktokendesk.market.rpc.MarketRpc;
import dev.stocktokendesk.market.rpc.MarketRpcLimits;

import static dev.stocktokendesk.RobinhoodChain.MAINNET_ID;

import com.fasterxml.jackson.annotation.JsonUnwrapped;
import java.io.IOException;
import java.time.Clock;
import java.util.LinkedHashMap;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import dev.stocktokendesk.api.ApiFailure;

final class MainnetExecutionService {
    private static final String RPC_GET_BLOCK_METHOD = MarketRpcMethods.ETH_GET_BLOCK_BY_NUMBER;
    private static final int MAX_ACTIVE_PLANS = 8192;

    record Policy(int ttlSeconds, int maxBlockLag) {
        Policy {
            if (ttlSeconds <= 0 || maxBlockLag < 0) throw new IllegalArgumentException("Invalid production quote policy");
        }
    }
    record Issued(String planId, @JsonUnwrapped ExecutionPlans.Plan plan) {}
    record Wallet(Integer chainId, String account) {}
    private record Active(String account, long deadline, long height, String hash) {}

    private enum ConflictReason {
        UNKNOWN_PLAN("unknown_plan"),
        WRONG_CHAIN("wrong_chain"),
        ACCOUNT_MISMATCH("account_mismatch"),
        EXPIRED("expired"),
        ANCHOR_CHANGED("anchor_changed"),
        BLOCK_LAG("block_lag"),
        HEAD_CHANGED("head_changed"),
        HEAD_TIME("head_time");

        private final String code;

        ConflictReason(String code) {
            this.code = code;
        }
    }

    private enum UnavailableReason {
        ELIGIBILITY_REQUEST("eligibility.request."),
        EXECUTION_CHAIN("execution.chain."),
        EXECUTION_ANCHOR("execution.anchor."),
        EXECUTION_HEAD("execution.head."),
        POLICY_NOT_CONFIGURED("execution.policy.not_configured");

        private final String code;

        UnavailableReason(String code) {
            this.code = code;
        }
    }

    private final QuoteServiceRegistry quotes;
    private final Policy policy;
    private final MarketRpc rpc;
    private final AccountEligibility eligibility;
    private final Clock clock;
    private final LinkedHashMap<String, Active> active = new LinkedHashMap<>();

    MainnetExecutionService(V3QuoteService v3, V4QuoteService v4, Policy policy, MarketRpc rpc,
                               AccountEligibility eligibility, Clock clock) {
        this(new QuoteServiceRegistry(v3, v4), policy, rpc, eligibility, clock);
    }

    MainnetExecutionService(QuoteServiceRegistry quotes, Policy policy, MarketRpc rpc,
            AccountEligibility eligibility, Clock clock) {
        this.quotes = quotes;
        this.policy = policy;
        this.rpc = rpc;
        this.eligibility = eligibility;
        this.clock = clock;
    }

    Issued issue(ExecutionPlans.Request request) {
        configured();
        ExecutionPlans.Plan plan = ExecutionPlans.build(request, quotes, rpc, MAINNET_ID, policy.ttlSeconds(), policy.maxBlockLag());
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
        if (anchor == null) throw conflict(ConflictReason.UNKNOWN_PLAN);
        if (!Integer.valueOf(MAINNET_ID).equals(wallet.chainId())) throw conflict(ConflictReason.WRONG_CHAIN);
        if (!anchor.account().equalsIgnoreCase(wallet.account())) throw conflict(ConflictReason.ACCOUNT_MISMATCH);
        check(anchor);
    }

    private void check(Active anchor) {
        if (clock.instant().getEpochSecond() >= anchor.deadline()) throw conflict(ConflictReason.EXPIRED);
        try {
            eligibility.require(anchor.account(), anchor.deadline());
        } catch (IOException failure) {
            throw unavailable(UnavailableReason.ELIGIBILITY_REQUEST, MarketRpc.reason(failure), failure);
        }
        try {
            rpc.verifyChain();
        } catch (IOException failure) {
            throw unavailable(UnavailableReason.EXECUTION_CHAIN, MarketRpc.reason(failure), failure);
        }
        try {
            JsonNode block = block(EvmAddressFormat.PREFIX + Long.toHexString(anchor.height()));
            if (!anchor.hash().equalsIgnoreCase(MarketRpc.hash(block, MarketRpcFields.BLOCK_HEADER_HASH))
                    || anchor.height() != MarketRpc.quantity(block, MarketRpcFields.BLOCK_HEADER_NUMBER, MarketRpcLimits.BLOCK_NUMBER_MAX_BITS)) {
                throw conflict(ConflictReason.ANCHOR_CHANGED);
            }
        } catch (IOException failure) {
            throw unavailable(UnavailableReason.EXECUTION_ANCHOR, MarketRpc.reason(failure), failure);
        }
        try {
            JsonNode head = block(MarketRpcFields.LATEST_BLOCK_TAG);
            long height = MarketRpc.quantity(head, MarketRpcFields.BLOCK_HEADER_NUMBER, MarketRpcLimits.BLOCK_NUMBER_MAX_BITS);
            long timestamp = MarketRpc.quantity(head, MarketRpcFields.BLOCK_TIMESTAMP, MarketRpcLimits.BLOCK_NUMBER_MAX_BITS);
            long now = clock.instant().getEpochSecond();
            long quoteTime = anchor.deadline() - policy.ttlSeconds();
            if (height < anchor.height() || height - anchor.height() > policy.maxBlockLag()) throw conflict(ConflictReason.BLOCK_LAG);
            if (height == anchor.height() && !anchor.hash().equalsIgnoreCase(MarketRpc.hash(head, MarketRpcFields.BLOCK_HEADER_HASH))) throw conflict(ConflictReason.HEAD_CHANGED);
            if (timestamp < quoteTime || timestamp > now || now - timestamp >= policy.ttlSeconds()) throw conflict(ConflictReason.HEAD_TIME);
            if (now >= anchor.deadline()) throw conflict(ConflictReason.EXPIRED);
        } catch (IOException failure) {
            throw unavailable(UnavailableReason.EXECUTION_HEAD, MarketRpc.reason(failure), failure);
        }
    }

    private com.fasterxml.jackson.databind.JsonNode block(String tag) throws IOException {
        return rpc.call(RPC_GET_BLOCK_METHOD, MarketRpc.JSON.createArrayNode().add(tag).add(false));
    }

    boolean available() {
        return policy != null && rpc != null && eligibility != null;
    }

    private void configured() {
        if (!available()) throw unavailable(UnavailableReason.POLICY_NOT_CONFIGURED, null, null);
    }
    private static ApiFailure conflict(ConflictReason reason) {
        return new ApiFailure(HttpStatus.CONFLICT, ApiErrorCode.MAINNET_PLAN_CONFLICT.value(), "Request a new mainnet plan", "execution.recheck." + reason.code, null);
    }
    private static ApiFailure unavailable(UnavailableReason reason, String detail, IOException cause) {
        String diagnostic = reason.code + (detail == null ? "" : detail);
        return new ApiFailure(HttpStatus.SERVICE_UNAVAILABLE, ApiErrorCode.EXECUTION_UNAVAILABLE.value(), "Mainnet execution checks unavailable", diagnostic, cause);
    }
}
