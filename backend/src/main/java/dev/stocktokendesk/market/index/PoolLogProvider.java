package dev.stocktokendesk.market.index;

import java.io.IOException;
import java.util.List;

public interface PoolLogProvider {
    List<RawPoolLog> logs(PoolLogQuery query) throws IOException;
}
