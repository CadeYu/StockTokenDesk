package dev.stocktokendesk.market.execution;

import static dev.stocktokendesk.RobinhoodChain.MAINNET_ID;

final class ExecutionFailureMessages {
    private static final String MAINNET_CHECKS_UNAVAILABLE = "Mainnet execution checks unavailable";
    private static final String FORK_CHECKS_UNAVAILABLE = "Fork execution checks unavailable";
    private static final String INVALID_EXECUTION_PLAN = "Invalid execution plan request";
    private static final String QUOTE_BLOCK_CHANGED = "Quote block changed";
    private static final String REQUEST_NEW_MAINNET_PLAN = "Request a new mainnet plan";
    private static final String ACCOUNT_INELIGIBLE = "Account is ineligible";

    private ExecutionFailureMessages() {
    }

    static String checksUnavailable(int signingChainId) {
        return signingChainId == MAINNET_ID ? MAINNET_CHECKS_UNAVAILABLE : FORK_CHECKS_UNAVAILABLE;
    }

    static String mainnetChecksUnavailable() {
        return MAINNET_CHECKS_UNAVAILABLE;
    }

    static String invalidExecutionPlan() {
        return INVALID_EXECUTION_PLAN;
    }

    static String quoteBlockChanged() {
        return QUOTE_BLOCK_CHANGED;
    }

    static String requestNewMainnetPlan() {
        return REQUEST_NEW_MAINNET_PLAN;
    }

    static String accountIneligible() {
        return ACCOUNT_INELIGIBLE;
    }
}
