package dev.stocktokendesk.market.quote;

import java.math.BigInteger;

import static dev.stocktokendesk.market.quote.QuoteTerms.*;

import java.io.IOException;
import java.time.Instant;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

public final class V3QuoteService {
    private static final Logger LOG = LoggerFactory.getLogger(V3QuoteService.class);
    private final V3Quoter quoter;

    public V3QuoteService(V3Quoter quoter) {
        this.quoter = quoter;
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
        if (quoter == null) throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Quote RPC is not configured");
        boolean buy = direction == Direction.BUY;
        try {
            V3Quoter.Observation observation = quoter.quote(route, buy, amount);
            BigInteger minimum = minimumOutput(observation.amountOut(), slippageBps);
            if (minimum.signum() == 0) throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY, "Minimum output rounds to zero");
            return new Quote(PreviewKind.V3_EXACT_INPUT_PREVIEW, route.chainId(), route.poolId(), route.feePips(), route.quoter(),
                    direction, route.input(buy), route.output(buy), amountInRaw, observation.amountOut().toString(),
                    slippageBps, minimum.toString(), observation.blockNumber(), observation.blockHash(), Instant.now(), false);
        } catch (V3Quoter.QuoteUnavailable unavailable) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY, "No full exact-input quote for this amount");
        } catch (IOException failure) {
            LOG.warn("V3 quote source unavailable ({})", failure.getClass().getSimpleName());
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Quote source unavailable");
        }
    }

}
