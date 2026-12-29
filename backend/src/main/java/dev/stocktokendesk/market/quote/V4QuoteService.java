package dev.stocktokendesk.market.quote;

import static dev.stocktokendesk.market.quote.QuoteTerms.*;

import dev.stocktokendesk.chain.AbiIntegerLimits;
import java.io.IOException;
import java.math.BigInteger;
import java.time.Clock;
import java.time.Instant;

public final class V4QuoteService implements ProtocolQuoteService {
    private final V4Quoter quoter;
    private final Clock clock;

    public V4QuoteService(V4Quoter quoter) {
        this(quoter, Clock.systemUTC());
    }

    V4QuoteService(V4Quoter quoter, Clock clock) {
        this.quoter = quoter;
        this.clock = clock;
    }

    public record PoolKey(String currency0, String currency1, int feePips, int tickSpacing, String hooks) {}

    public record Quote(PreviewKind kind, int chainId, String poolId, String poolManager, PoolKey poolKey, String quoter,
                        Direction direction, Asset tokenIn, Asset tokenOut, String amountInRaw,
                        String expectedOutRaw, int slippageBps, String minimumOutRaw,
                        long blockNumber, String blockHash, Instant observedAt, boolean executable) implements QuoteAnchor {}

    Quote quote(int chainId, String pool, Direction direction, String amountInRaw, int slippageBps) {
        VerifiedRoute route = VerifiedRoutes.REGISTRY.forPool(chainId, UniswapProtocol.V4, pool);
        return quote(route, direction, amountInRaw, slippageBps);
    }

    public Quote quote(VerifiedRoute route, Direction direction, String amountInRaw, int slippageBps) {
        UniswapProtocol protocol = UniswapProtocol.V4;
        if (!route.quoteSupported()) {
            throw QuoteFailures.observeOnlyPool();
        }
        BigInteger amount = QuoteTerms.input(amountInRaw, AbiIntegerLimits.UINT128_BITS, slippageBps);
        if (quoter == null) throw QuoteFailures.rpcNotConfigured(protocol);
        boolean buy = direction == Direction.BUY;
        try {
            V4Quoter.Observation observation = quoter.quote(route, buy, amount);
            BigInteger minimum = minimumOutputOrThrow(observation.amountOut(), slippageBps, protocol);
            return new Quote(PreviewKind.V4_EXACT_INPUT_PREVIEW, route.chainId(), route.poolId(), UniswapProtocol.V4.poolManagerAddress(),
                    new PoolKey(route.currency0(), route.currency1(), route.feePips(), route.tickSpacing(), route.hooks()), route.quoter(),
                    direction, route.input(buy), route.output(buy), amountInRaw, observation.amountOut().toString(),
                    slippageBps, minimum.toString(), observation.blockNumber(), observation.blockHash(), clock.instant(), false);
        } catch (V4Quoter.QuoteUnavailable unavailable) {
            throw QuoteFailures.unavailable(unavailable);
        } catch (IOException failure) {
            throw QuoteFailures.sourceUnavailable(protocol, failure);
        }
    }

}
