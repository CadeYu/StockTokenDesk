package dev.stocktokendesk.market.quote;

import dev.stocktokendesk.market.rpc.MarketRpc;
import java.io.IOException;

final class SourceFailure extends IOException {
    private final String diagnostic;

    SourceFailure(String operation, IOException cause) {
        super(operation, cause);
        diagnostic = operation + "." + MarketRpc.reason(cause);
    }

    static String diagnostic(IOException failure) {
        return failure instanceof SourceFailure source ? source.diagnostic : "quoter." + MarketRpc.reason(failure);
    }
}
