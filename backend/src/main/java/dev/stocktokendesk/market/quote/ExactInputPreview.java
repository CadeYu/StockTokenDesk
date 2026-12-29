package dev.stocktokendesk.market.quote;

import dev.stocktokendesk.market.quote.QuoteTerms.Asset;
import dev.stocktokendesk.market.quote.QuoteTerms.Direction;
import java.io.IOException;
import java.math.BigInteger;
import java.time.Clock;
import java.time.Instant;

record ExactInputPreview(UniswapProtocol protocol, Source source, Clock clock) {
    record Result(Asset tokenIn, Asset tokenOut, String expectedOutRaw, String minimumOutRaw,
                  long blockNumber, String blockHash, Instant observedAt) {}

    interface Source {
        Observation quote(VerifiedRoute route, boolean buy, BigInteger amount) throws IOException;
    }

    interface Observation {
        long blockNumber();
        String blockHash();
        BigInteger amountOut();
    }

    Result request(VerifiedRoute route, Direction direction, String amountInRaw, int slippageBps) {
        BigInteger amount = QuoteTerms.input(amountInRaw, protocol, slippageBps);
        if (source == null) throw QuoteFailures.rpcNotConfigured(protocol);
        boolean buy = direction == Direction.BUY;
        Observation observation;
        try {
            observation = source.quote(route, buy, amount);
        } catch (IOException failure) {
            throw QuoteFailures.fromSource(protocol, failure);
        }
        BigInteger expected = observation.amountOut();
        BigInteger minimum = QuoteTerms.minimumOutputOrThrow(expected, slippageBps, protocol);
        return new Result(route.input(buy), route.output(buy), expected.toString(), minimum.toString(),
                observation.blockNumber(), observation.blockHash(), clock.instant());
    }
}
