package dev.stocktokendesk.market.quote;

import static dev.stocktokendesk.market.quote.QuoteTerms.*;

import dev.stocktokendesk.chain.AbiIntegerLimits;
import java.io.IOException;
import java.math.BigInteger;
import java.time.Clock;
import java.time.Instant;

public final class V3QuoteService implements ProtocolQuoteService {
    private final V3Quoter quoter;
    private final Clock clock;

    public V3QuoteService(V3Quoter quoter) {
        this(quoter, Clock.systemUTC());
    }

    V3QuoteService(V3Quoter quoter, Clock clock) {
        this.quoter = quoter;
        this.clock = clock;
    }

    public record Quote(PreviewKind kind, int chainId, String pool, int feePips, String quoter,
                        Direction direction, Asset tokenIn, Asset tokenOut, String amountInRaw,
                        String expectedOutRaw, int slippageBps, String minimumOutRaw,
                        long blockNumber, String blockHash, Instant observedAt, boolean executable) implements QuoteAnchor {}

    Quote quote(int chainId, String pool, Direction direction, String amountInRaw, int slippageBps) {
        VerifiedRoute route = VerifiedRoutes.REGISTRY.forPool(chainId, UniswapProtocol.V3, pool);
        return quote(route, direction, amountInRaw, slippageBps);
    }

    public Quote quote(VerifiedRoute route, Direction direction, String amountInRaw, int slippageBps) {
        BigInteger amount = QuoteTerms.input(amountInRaw, AbiIntegerLimits.INT256_POSITIVE_BITS, slippageBps);
        UniswapProtocol protocol = UniswapProtocol.V3;
        if (quoter == null) throw QuoteFailures.rpcNotConfigured(protocol);
        boolean buy = direction == Direction.BUY;
        try {
            V3Quoter.Observation observation = quoter.quote(route, buy, amount);
            BigInteger minimum = minimumOutputOrThrow(observation.amountOut(), slippageBps, protocol);
            return new Quote(PreviewKind.V3_EXACT_INPUT_PREVIEW, route.chainId(), route.poolId(), route.feePips(), route.quoter(),
                    direction, route.input(buy), route.output(buy), amountInRaw, observation.amountOut().toString(),
                    slippageBps, minimum.toString(), observation.blockNumber(), observation.blockHash(), clock.instant(), false);
        } catch (V3Quoter.QuoteUnavailable unavailable) {
            throw QuoteFailures.unavailable(unavailable);
        } catch (IOException failure) {
            throw QuoteFailures.sourceUnavailable(protocol, failure);
        }
    }

}
