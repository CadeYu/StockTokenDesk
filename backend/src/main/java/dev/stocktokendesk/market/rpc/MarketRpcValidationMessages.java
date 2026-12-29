package dev.stocktokendesk.market.rpc;

public final class MarketRpcValidationMessages {
    public static final String EXPECTED_LOG_ARRAY = "expected log array";
    public static final String UNEXPECTED_BLOCK_NUMBER = "unexpected block number";
    public static final String RPC_QUANTITY_NEGATIVE = "RPC quantity must not be negative";
    public static final String EXECUTION_REVERTED = "eth_call execution reverted";

    public static String invalidQuantity(String key) {
        return "invalid quantity: " + key;
    }

    public static String quantityOverflow(String key) {
        return "quantity overflow: " + key;
    }

    public static String invalidHash(String key) {
        return "invalid hash: " + key;
    }

    private MarketRpcValidationMessages() {
    }
}
