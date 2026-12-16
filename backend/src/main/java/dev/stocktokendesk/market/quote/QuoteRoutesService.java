package dev.stocktokendesk.market.quote;

import dev.stocktokendesk.api.ApiFailure;
import java.util.List;
import org.springframework.http.HttpStatus;

public final class QuoteRoutesService {
    private final boolean localFork;
    private final boolean mainnetExecution;

    public QuoteRoutesService(boolean localFork, boolean mainnetExecution) {
        this.localFork = localFork;
        this.mainnetExecution = mainnetExecution;
    }

    record Route(String protocol, String poolId, int feePips, String quoter) {}
    record Routes(boolean localFork, boolean mainnetExecution, int chainId, QuoteTerms.Asset stock,
                  QuoteTerms.Asset settlement, List<Route> routes) {
        Routes(boolean localFork, int chainId, QuoteTerms.Asset stock, QuoteTerms.Asset settlement, List<Route> routes) {
            this(localFork, false, chainId, stock, settlement, routes);
        }
    }

    Routes routes(int chainId, String address) {
        if (chainId <= 0 || !address.matches("0x[0-9a-fA-F]{40}")) {
            throw new ApiFailure(HttpStatus.BAD_REQUEST, "INVALID_TOKEN", "Invalid token identity", "route.token.invalid", null);
        }
        List<VerifiedRoute> matches = VerifiedRoutes.REGISTRY.forStock(chainId, address);
        if (!matches.isEmpty()) {
            VerifiedRoute first = matches.getFirst();
            boolean reviewed = !VerifiedRoutes.EXECUTION.forStock(chainId, address).isEmpty();
            return new Routes(localFork && reviewed,
                    mainnetExecution && reviewed, chainId, first.stock(), first.settlement(),
                    matches.stream().map(r -> new Route(r.protocol().wireName(), r.poolId(), r.feePips(), r.quoter())).toList());
        }
        return new Routes(localFork, chainId, null, null, List.of());
    }
}
