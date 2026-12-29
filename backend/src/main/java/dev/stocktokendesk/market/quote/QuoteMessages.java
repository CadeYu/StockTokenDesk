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
    static final String V3_AMOUNT_REQUIRED = "amountIn must be a positive int256";
    static final String V4_AMOUNT_REQUIRED = "amount must be a positive uint128";
    private static final String FACTORY_NOT_CONFIGURED_PREFIX = "Factory is not configured for ";
    private static final String POOL_MANAGER_NOT_CONFIGURED_PREFIX = "Pool manager is not configured for ";
    private static final String DEFAULT_HOOKS_NOT_CONFIGURED_PREFIX = "Default hooks are not configured for ";
    private static final String QUOTE_SERVICE_NOT_FOUND_PREFIX = "No quote service for ";
    private static final String CONFIGURED_QUOTE_SERVICES_REQUIRED = "configured quote services";
    private static final String QUOTE_SERVICE_REQUIRED_PREFIX = "quote service for ";

    static String factoryNotConfigured(String protocol) {
        return FACTORY_NOT_CONFIGURED_PREFIX + protocol;
    }

    static String poolManagerNotConfigured(String protocol) {
        return POOL_MANAGER_NOT_CONFIGURED_PREFIX + protocol;
    }

    static String defaultHooksNotConfigured(String protocol) {
        return DEFAULT_HOOKS_NOT_CONFIGURED_PREFIX + protocol;
    }

    static String quoteServiceNotFound(String protocol) {
        return QUOTE_SERVICE_NOT_FOUND_PREFIX + protocol;
    }

    static String configuredQuoteServicesRequired() {
        return CONFIGURED_QUOTE_SERVICES_REQUIRED;
    }

    static String quoteServiceRequired(String protocol) {
        return QUOTE_SERVICE_REQUIRED_PREFIX + protocol;
    }

    private QuoteMessages() {
    }
}
