package dev.stocktokendesk.market.quote;

import static dev.stocktokendesk.market.quote.QuoteTerms.*;

import java.time.Clock;
import java.time.Instant;

public final class V3QuoteService implements ProtocolQuoteService {
    private final ExactInputPreview previews;

    public V3QuoteService(V3Quoter quoter) {
        this(quoter, Clock.systemUTC());
    }

    V3QuoteService(V3Quoter quoter, Clock clock) {
        previews = new ExactInputPreview(UniswapProtocol.V3, quoter, clock);
    }

    public record Quote(PreviewKind kind, int chainId, String pool, int feePips, String quoter,
                        Direction direction, Asset tokenIn, Asset tokenOut, String amountInRaw,
                        String expectedOutRaw, int slippageBps, String minimumOutRaw,
                        long blockNumber, String blockHash, Instant observedAt, boolean executable) implements QuoteAnchor {}

    Quote quote(int chainId, String pool, Direction direction, String amountInRaw, int slippageBps) {
        VerifiedRoute route = VerifiedRoutes.REGISTRY.forPool(chainId, UniswapProtocol.V3, pool);
        return quote(route, direction, amountInRaw, slippageBps);
    }

    @Override
    public Quote quote(VerifiedRoute route, Direction direction, String amountInRaw, int slippageBps) {
        ExactInputPreview.Result preview = previews.request(route, direction, amountInRaw, slippageBps);
        return new Quote(PreviewKind.V3_EXACT_INPUT_PREVIEW, route.chainId(), route.poolId(),
                route.feePips(), route.quoter(), direction, preview.tokenIn(), preview.tokenOut(),
                amountInRaw, preview.expectedOutRaw(), slippageBps, preview.minimumOutRaw(),
                preview.blockNumber(), preview.blockHash(), preview.observedAt(), false);
    }
}
