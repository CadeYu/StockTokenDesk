package dev.stocktokendesk.market.quote;

public final class QuoteDiagnostics {
    public static final String INVALID_SLIPPAGE = "quote.slippage.invalid";
    public static final String INVALID_AMOUNT = "quote.amount.invalid";
    public static final String AMOUNT_OUT_OF_RANGE = "quote.amount.out_of_range";
    public static final String INVALID_TOKEN = "route.token.invalid";
    public static final String UNSUPPORTED_PROTOCOL = "route.protocol.unsupported";
    public static final String INVALID_POOL = "route.pool.invalid";
    public static final String UNSUPPORTED_POOL = "route.pool.unsupported";

    private QuoteDiagnostics() {
    }
}
