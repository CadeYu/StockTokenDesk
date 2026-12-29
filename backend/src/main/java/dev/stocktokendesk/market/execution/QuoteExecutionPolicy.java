package dev.stocktokendesk.market.execution;

record QuoteExecutionPolicy(int ttlSeconds, int maxBlockLag) {
    QuoteExecutionPolicy {
        if (ttlSeconds <= 0 || maxBlockLag < 0) {
            throw new IllegalArgumentException("Invalid quote execution policy");
        }
    }
}
