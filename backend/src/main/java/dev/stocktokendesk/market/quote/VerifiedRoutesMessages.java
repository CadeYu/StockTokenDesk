package dev.stocktokendesk.market.quote;

final class VerifiedRoutesMessages {
    static final String INVALID_EXECUTION_WHITELIST = "Invalid execution whitelist";
    static final String INVALID_POOL_INVENTORY = "Invalid RHJ/USDG pool inventory";
    static final String MISSING_TRADING_RESOURCE_PREFIX = "Missing trading/";
    static final String DUPLICATE_POOL_PREFIX = "Duplicate pool: ";
    static final String CONFLICTING_ASSET_METADATA_PREFIX = "Conflicting asset metadata: ";
    static final String SHARED_SETTLEMENT_REQUIRED = "Quote routes must share one settlement asset per stock";

    private VerifiedRoutesMessages() {}
}
