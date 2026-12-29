package dev.stocktokendesk.market.quote;

final class QuoteMessages {
    static final String UNSUPPORTED_PROTOCOL = "Unsupported protocol";
    static final String INVALID_POOL_IDENTITY = "Invalid pool identity";
    static final String UNSUPPORTED_POOL = "Unsupported pool";
    static final String QUOTE_RPC_NOT_CONFIGURED = "Quote RPC is not configured";
    static final String QUOTE_SOURCE_UNAVAILABLE = "Quote source unavailable";
    static final String INVALID_SLIPPAGE = "Invalid slippage in basis points";
    static final String INVALID_AMOUNT = "Expected a positive decimal amount in base units";
    static final String AMOUNT_OUT_OF_RANGE = "Amount exceeds protocol exact input range";
    static final String MINIMUM_OUTPUT_ROUNDED_ZERO = "Minimum output rounds to zero";
    static final String NO_FULL_EXACT_INPUT_QUOTE = "No full exact-input quote for this amount";
    static final String OBSERVE_ONLY_POOL = "Observe-only pool";

    private QuoteMessages() {
    }
}
