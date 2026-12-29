package dev.stocktokendesk.market.quote;

import dev.stocktokendesk.api.ApiErrorCode;
import dev.stocktokendesk.api.ApiFailure;
import java.math.BigInteger;

import static dev.stocktokendesk.market.quote.QuoteTerms.*;

import java.io.IOException;
import java.time.Clock;
import java.time.Instant;
import org.springframework.http.HttpStatus;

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
        BigInteger amount = QuoteTerms.input(amountInRaw, V3Quoter.MAX_INPUT_BITS, slippageBps);
        String protocol = UniswapProtocol.V3.wireName();
        if (quoter == null) throw new ApiFailure(HttpStatus.SERVICE_UNAVAILABLE, ApiErrorCode.QUOTE_RPC_NOT_CONFIGURED.value(), "Quote RPC is not configured", protocol + ".rpc.not_configured", null);
        boolean buy = direction == Direction.BUY;
        try {
            V3Quoter.Observation observation = quoter.quote(route, buy, amount);
            BigInteger minimum = minimumOutput(observation.amountOut(), slippageBps);
            if (minimum.signum() == 0) throw new ApiFailure(HttpStatus.UNPROCESSABLE_ENTITY, ApiErrorCode.MINIMUM_OUTPUT_ROUNDS_TO_ZERO.value(), "Minimum output rounds to zero", protocol + ".minimum_output.rounded_zero", null);
            return new Quote(PreviewKind.V3_EXACT_INPUT_PREVIEW, route.chainId(), route.poolId(), route.feePips(), route.quoter(),
                    direction, route.input(buy), route.output(buy), amountInRaw, observation.amountOut().toString(),
                    slippageBps, minimum.toString(), observation.blockNumber(), observation.blockHash(), clock.instant(), false);
        } catch (V3Quoter.QuoteUnavailable unavailable) {
            throw new ApiFailure(HttpStatus.UNPROCESSABLE_ENTITY, ApiErrorCode.QUOTE_UNAVAILABLE_FOR_AMOUNT.value(), "No full exact-input quote for this amount", protocol + ".quoter." + unavailable.reason, unavailable);
        } catch (IOException failure) {
            throw new ApiFailure(HttpStatus.SERVICE_UNAVAILABLE, ApiErrorCode.QUOTE_SOURCE_UNAVAILABLE.value(), "Quote source unavailable",
                    protocol + "." + SourceFailure.diagnostic(failure), failure);
        }
    }

}
