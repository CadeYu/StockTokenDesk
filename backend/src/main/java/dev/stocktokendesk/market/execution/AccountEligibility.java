package dev.stocktokendesk.market.execution;

import java.io.IOException;

@FunctionalInterface
interface AccountEligibility {
    void require(String account, long deadline) throws IOException;
}
