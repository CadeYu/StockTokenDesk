package dev.stocktokendesk.market.execution;

import static dev.stocktokendesk.RobinhoodChain.MAINNET_ID;

final class ExecutionFailureMessages {
    private static final String MAINNET_CHECKS_UNAVAILABLE = "Mainnet execution checks unavailable";
    private static final String FORK_CHECKS_UNAVAILABLE = "Fork execution checks unavailable";

    private ExecutionFailureMessages() {
    }

    static String checksUnavailable(int signingChainId) {
        return signingChainId == MAINNET_ID ? MAINNET_CHECKS_UNAVAILABLE : FORK_CHECKS_UNAVAILABLE;
    }

    static String mainnetChecksUnavailable() {
        return MAINNET_CHECKS_UNAVAILABLE;
    }
}
