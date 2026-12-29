package dev.stocktokendesk.market.execution;

record QuoteExecutionPolicy(int ttlSeconds, int maxBlockLag) {
    private static final int MIN_TTL_SECONDS = 1;
    private static final int MIN_BLOCK_LAG = 0;
    QuoteExecutionPolicy {
        if (ttlSeconds < MIN_TTL_SECONDS || maxBlockLag < MIN_BLOCK_LAG) {
            throw new IllegalArgumentException(ExecutionFailureMessages.invalidQuoteExecutionPolicy());
        }
    }
}
