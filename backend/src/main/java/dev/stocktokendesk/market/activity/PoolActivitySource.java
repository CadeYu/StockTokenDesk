package dev.stocktokendesk.market.activity;

enum PoolActivitySource {
    RPC_INDEXER,
    STATIC_SNAPSHOT;

    String key() {
        return name();
    }
}
