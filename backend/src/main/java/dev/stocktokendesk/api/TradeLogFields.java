package dev.stocktokendesk.api;

public interface TradeLogFields {
    String protocol();
    String pool();
    Enum<?> direction();
    String amountInRaw();
    int slippageBps();
}
