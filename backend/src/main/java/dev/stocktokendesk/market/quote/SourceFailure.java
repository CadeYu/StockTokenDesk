package dev.stocktokendesk.market.quote;

import dev.stocktokendesk.market.rpc.MarketRpc;
import java.io.IOException;

final class SourceFailure extends IOException {
    enum Operation {
        CHAIN("chain"),
        HEAD("head"),
        FACTORY("factory"),
        POOL_MANAGER("pool_manager");

        private final String code;

        Operation(String code) {
            this.code = code;
        }

        String code() {
            return code;
        }
    }

    private final String diagnostic;

    SourceFailure(Operation operation, IOException cause) {
        super(operation.code(), cause);
        diagnostic = operation.code() + "." + MarketRpc.reason(cause);
    }

    static String diagnostic(IOException failure) {
        return failure instanceof SourceFailure source ? source.diagnostic : "quoter." + MarketRpc.reason(failure);
    }
}
