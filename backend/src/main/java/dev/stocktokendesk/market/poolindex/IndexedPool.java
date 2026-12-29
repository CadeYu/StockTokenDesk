package dev.stocktokendesk.market.poolindex;

import dev.stocktokendesk.market.MarketIdentity;
import dev.stocktokendesk.market.quote.VerifiedRoute;

import dev.stocktokendesk.market.quote.UniswapProtocol;
import dev.stocktokendesk.market.quote.V3Quoter;
import dev.stocktokendesk.market.quote.VerifiedRoutes;

import java.util.Optional;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import static dev.stocktokendesk.RobinhoodChain.MAINNET_ID;

public record IndexedPool(int chainId, String address) {
    public static final IndexedPool RBLX_USDG_V3 = new IndexedPool(MAINNET_ID, V3Quoter.POOL);

    public IndexedPool {
        if (chainId != MAINNET_ID || !MarketIdentity.isTokenAddress(address)) {
            throw new IllegalArgumentException("Invalid v3 pool identity");
        }
        address = MarketIdentity.normalizeTokenAddress(address);
    }

    public static Optional<IndexedPool> verified(int chainId, String address) {
        try {
            VerifiedRoute route = VerifiedRoutes.REGISTRY.forPool(chainId, UniswapProtocol.V3, address);
            return Optional.of(new IndexedPool(route.chainId(), route.poolId()));
        } catch (ResponseStatusException failure) {
            if (!HttpStatus.NOT_FOUND.equals(failure.getStatusCode())) throw failure;
            return Optional.empty();
        }
    }
}
