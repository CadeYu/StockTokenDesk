package dev.stocktokendesk.market.quote;

import static dev.stocktokendesk.market.quote.QuoteTerms.*;

import java.time.Clock;
import java.time.Instant;

public final class V4QuoteService implements ProtocolQuoteService {
    private final ExactInputPreview previews;

    public V4QuoteService(V4Quoter quoter) {
        this(quoter, Clock.systemUTC());
    }

    V4QuoteService(V4Quoter quoter, Clock clock) {
        previews = new ExactInputPreview(UniswapProtocol.V4, quoter, clock);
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

    @Override
    public Quote quote(VerifiedRoute route, Direction direction, String amountInRaw, int slippageBps) {
        if (!route.quoteSupported()) throw QuoteFailures.observeOnlyPool();
        ExactInputPreview.Result preview = previews.request(route, direction, amountInRaw, slippageBps);
        return new Quote(PreviewKind.V4_EXACT_INPUT_PREVIEW, route.chainId(), route.poolId(),
                UniswapProtocol.V4.poolManagerAddress(),
                new PoolKey(route.currency0(), route.currency1(), route.feePips(), route.tickSpacing(), route.hooks()),
                route.quoter(), direction, preview.tokenIn(), preview.tokenOut(),
                amountInRaw, preview.expectedOutRaw(), slippageBps, preview.minimumOutRaw(),
                preview.blockNumber(), preview.blockHash(), preview.observedAt(), false);
    }
}
