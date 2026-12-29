package dev.stocktokendesk.market.execution;

import dev.stocktokendesk.market.quote.VerifiedRoute;
import java.math.BigInteger;

interface ProtocolSwapCallEncoder {
    String router();

    String spender();

    String encode(VerifiedRoute route, boolean buy, String account, BigInteger amount, BigInteger minimum,
            long deadline);
}
