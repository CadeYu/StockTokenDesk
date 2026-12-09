package dev.stocktokendesk.market.execution;

import dev.stocktokendesk.market.quote.QuoteRoutesService;
import dev.stocktokendesk.market.quote.V3QuoteService;
import dev.stocktokendesk.market.quote.V3Quoter;
import dev.stocktokendesk.market.quote.V4QuoteService;
import dev.stocktokendesk.market.quote.V4Quoter;
import dev.stocktokendesk.market.rpc.MarketRpc;

import static dev.stocktokendesk.RobinhoodChain.MAINNET_ID;

import java.net.URI;
import java.time.Clock;
import java.util.Optional;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.core.env.Environment;

@Configuration(proxyBeanMethods = false)
public class MarketTradingConfiguration {
    static final String FORK_PROFILE = "local-fork";
    static final String MAINNET_EXECUTION_PROFILE = "mainnet-execution & !local-fork";

    @Bean
    V3QuoteService v3QuoteService(Environment env) {
        var rpc = quoteRpc(env);
        return new V3QuoteService(rpc == null ? null : new V3Quoter(rpc));
    }

    @Bean
    V4QuoteService v4QuoteService(Environment env) {
        var rpc = quoteRpc(env);
        return new V4QuoteService(rpc == null ? null : new V4Quoter(rpc));
    }

    @Bean
    QuoteRoutesService quoteRoutesService(Environment env, Optional<MainnetExecutionService> mainnet) {
        return new QuoteRoutesService(env.matchesProfiles(FORK_PROFILE), mainnet.map(MainnetExecutionService::available).orElse(false));
    }

    @Bean
    @Profile(MAINNET_EXECUTION_PROFILE)
    MainnetExecutionService mainnetExecutionService(V3QuoteService v3, V4QuoteService v4, Environment env) {
        return new MainnetExecutionService(v3, v4, policy(env), mainnetRpc(env), AccountEligibility.configured(env), Clock.systemUTC());
    }

    @Bean
    @Profile(FORK_PROFILE)
    ForkExecutionService forkExecutionService(V3QuoteService v3, V4QuoteService v4, Environment env) {
        return new ForkExecutionService(v3, v4, forkRpc(env), env.getRequiredProperty("FORK_QUOTE_TTL_SECONDS", Integer.class),
                env.getRequiredProperty("FORK_QUOTE_MAX_BLOCK_LAG", Integer.class));
    }

    private static MarketRpc quoteRpc(Environment env) {
        return env.matchesProfiles(FORK_PROFILE) ? forkRpc(env) : mainnetRpc(env);
    }

    private static MainnetExecutionService.Policy policy(Environment env) {
        try {
            return new MainnetExecutionService.Policy(Integer.parseInt(env.getProperty("MAINNET_QUOTE_TTL_SECONDS")),
                    Integer.parseInt(env.getProperty("MAINNET_QUOTE_MAX_BLOCK_LAG")));
        } catch (IllegalArgumentException invalid) {
            return null;
        }
    }

    private static MarketRpc mainnetRpc(Environment env) {
        URI uri = MarketRpc.configuredEndpoint(env.getProperty("ROBINHOOD_RPC_URL", ""));
        return uri == null ? null : new MarketRpc(uri, MAINNET_ID);
    }

    private static MarketRpc forkRpc(Environment env) {
        var endpoint = URI.create(env.getRequiredProperty("FORK_RPC_URL"));
        if (!"http".equals(endpoint.getScheme()) || !"127.0.0.1".equals(endpoint.getHost())) {
            throw new IllegalArgumentException("FORK_RPC_URL must use HTTP on 127.0.0.1");
        }
        return new MarketRpc(endpoint, ForkExecutionService.SIGNING_CHAIN);
    }
}
