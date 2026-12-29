package dev.stocktokendesk.market.execution;

final class ExecutionDiagnostics {
    static final String INVALID_REQUEST = "execution.request.invalid";
    static final String ANCHOR_HASH_MISMATCH = "execution.anchor.hash_mismatch";
    private static final String PLAN_ANCHOR_PREFIX = "execution.plan_anchor.";
    private static final String RECHECK_PREFIX = "execution.recheck.";
    private static final String ELIGIBILITY_DECISION_PREFIX = "eligibility.decision.";
    static final String ELIGIBILITY_DENIED = ELIGIBILITY_DECISION_PREFIX + "denied";

    private ExecutionDiagnostics() {
    }

    static String planAnchor(String reason) {
        return PLAN_ANCHOR_PREFIX + reason;
    }

    static String recheck(String reason) {
        return RECHECK_PREFIX + reason;
    }

    static String eligibilityDecision(String reason) {
        return ELIGIBILITY_DECISION_PREFIX + reason;
    }
}
