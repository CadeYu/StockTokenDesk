package dev.stocktokendesk.market.quote;

import dev.stocktokendesk.api.ApiMessages;
import dev.stocktokendesk.chain.ChainIdFormat;

import dev.stocktokendesk.api.ApiErrorCode;
import static dev.stocktokendesk.RobinhoodChain.MAINNET_ID;

import dev.stocktokendesk.api.ApiFailure;
import dev.stocktokendesk.market.MarketIdentity;
import java.util.List;
import org.springframework.http.HttpStatus;

public final class QuoteRoutesService {
    private final boolean localFork;
    private final boolean mainnetExecution;

    public QuoteRoutesService(boolean localFork, boolean mainnetExecution) {
        this.localFork = localFork;
        this.mainnetExecution = mainnetExecution;
    }

    record Route(String protocol, String poolId, int feePips, String quoter, Integer tickSpacing, String hooks,
                 boolean quoteSupported, boolean executionReviewed) {
        Route(VerifiedRoute pool) {
            this(pool.protocol().wireName(), pool.poolId(), pool.feePips(), pool.quoter(), pool.tickSpacing(),
                    pool.hooks(), pool.quoteSupported(), VerifiedRoutes.EXECUTION.contains(pool));
        }
    }
    record Routes(boolean localFork, boolean mainnetExecution, int chainId, QuoteTerms.Asset stock,
                  QuoteTerms.Asset settlement, List<Route> routes, VerifiedRoutes.Metadata metadata) {}

    Routes routes(int chainId, String address) {
        if (!ChainIdFormat.isValid(chainId) || !MarketIdentity.isTokenAddress(address)) {
            throw new ApiFailure(HttpStatus.BAD_REQUEST, ApiErrorCode.INVALID_TOKEN.value(), ApiMessages.INVALID_TOKEN_IDENTITY, QuoteDiagnostics.INVALID_TOKEN, null);
        }
        List<VerifiedRoute> matches = VerifiedRoutes.REGISTRY.forStock(chainId, address);
        VerifiedRoutes.Metadata cutoff = chainId == MAINNET_ID ? VerifiedRoutes.metadata() : null;
        if (!matches.isEmpty()) {
            VerifiedRoute first = matches.getFirst();
            List<Route> routes = new java.util.ArrayList<>();
            boolean reviewed = false;
            for (VerifiedRoute match : matches) {
                Route route = new Route(match);
                routes.add(route);
                if (route.executionReviewed()) {
                    reviewed = true;
                }
            }
            return new Routes(localFork && reviewed,
                    mainnetExecution && reviewed, chainId, first.stock(), first.settlement(),
                    routes, cutoff);
        }
        return new Routes(false, false, chainId, null, null, List.of(), cutoff);
    }
}
