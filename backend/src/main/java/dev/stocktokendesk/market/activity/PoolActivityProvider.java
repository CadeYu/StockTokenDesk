package dev.stocktokendesk.market.activity;

import java.io.IOException;

public interface PoolActivityProvider {
    PoolActivityResult fetch(PoolActivityQuery query) throws IOException;
}
