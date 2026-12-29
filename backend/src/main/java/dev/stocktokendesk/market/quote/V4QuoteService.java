package dev.stocktokendesk.market.quote;

import dev.stocktokendesk.api.ApiErrorCode;
import dev.stocktokendesk.chain.AbiIntegerLimits;
import dev.stocktokendesk.api.ApiFailure;
import java.math.BigInteger;

import static dev.stocktokendesk.market.quote.QuoteTerms.*;

import java.io.IOException;
import java.time.Clock;
import java.time.Instant;
import org.springframework.http.HttpStatus;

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
        String protocol = UniswapProtocol.V4.wireName();
        if (!route.quoteSupported()) {
            throw new ApiFailure(HttpStatus.UNPROCESSABLE_ENTITY, ApiErrorCode.QUOTE_NOT_SUPPORTED.value(), "Observe-only pool", protocol + ".quote.unsupported", null);
        }
        BigInteger amount = QuoteTerms.input(amountInRaw, AbiIntegerLimits.UINT128_BITS, slippageBps);
        if (quoter == null) throw new ApiFailure(HttpStatus.SERVICE_UNAVAILABLE, ApiErrorCode.QUOTE_RPC_NOT_CONFIGURED.value(), "Quote RPC is not configured", protocol + ".rpc.not_configured", null);
        boolean buy = direction == Direction.BUY;
        try {
            V4Quoter.Observation observation = quoter.quote(route, buy, amount);
            BigInteger minimum = minimumOutput(observation.amountOut(), slippageBps);
            if (minimum.signum() == 0) throw new ApiFailure(HttpStatus.UNPROCESSABLE_ENTITY, ApiErrorCode.MINIMUM_OUTPUT_ROUNDS_TO_ZERO.value(), "Minimum output rounds to zero", protocol + ".minimum_output.rounded_zero", null);
            return new Quote(PreviewKind.V4_EXACT_INPUT_PREVIEW, route.chainId(), route.poolId(), UniswapProtocol.V4.poolManagerAddress(),
                    new PoolKey(route.currency0(), route.currency1(), route.feePips(), route.tickSpacing(), route.hooks()), route.quoter(),
                    direction, route.input(buy), route.output(buy), amountInRaw, observation.amountOut().toString(),
                    slippageBps, minimum.toString(), observation.blockNumber(), observation.blockHash(), clock.instant(), false);
        } catch (V4Quoter.QuoteUnavailable unavailable) {
            ApiFailure error = new ApiFailure(HttpStatus.UNPROCESSABLE_ENTITY, ApiErrorCode.INSUFFICIENT_LIQUIDITY.value(), unavailable.reason(),
                    protocol + ".quoter.insufficient_liquidity", unavailable);
            error.getBody().setProperty("reason", unavailable.reason());
            throw error;
        } catch (IOException failure) {
            throw new ApiFailure(HttpStatus.SERVICE_UNAVAILABLE, ApiErrorCode.QUOTE_SOURCE_UNAVAILABLE.value(), "Quote source unavailable",
                    protocol + "." + SourceFailure.diagnostic(failure), failure);
        }
    }

}
