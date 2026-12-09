package dev.stocktokendesk.market.quote;

public interface QuoteAnchor {
    long blockNumber();
    String blockHash();
    String minimumOutRaw();
}
