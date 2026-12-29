package dev.stocktokendesk.market.rpc;

public final class MarketRpcLimits {
    public static final int BLOCK_NUMBER_MAX_BITS = Long.SIZE - 1;
    public static final int QUANTITY_MAX_HEX_LENGTH = 18;
    public static final int LOG_INDEX_MAX_BITS = Integer.SIZE - 1;
    public static final int MAX_REVERT_DATA_HEX_LENGTH = 8_194;

    private MarketRpcLimits() {
    }
}
