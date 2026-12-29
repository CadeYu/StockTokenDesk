package dev.stocktokendesk.market.execution;

import dev.stocktokendesk.AnvilChain;
import dev.stocktokendesk.http.HttpScheme;
import dev.stocktokendesk.market.quote.QuoteRoutesService;
import dev.stocktokendesk.market.quote.V3QuoteService;
import dev.stocktokendesk.market.quote.V3Quoter;
import dev.stocktokendesk.market.quote.V4QuoteService;
import dev.stocktokendesk.market.quote.V4Quoter;
import dev.stocktokendesk.market.quote.UniswapProtocol;
import dev.stocktokendesk.market.quote.QuoteServiceRegistry;
import dev.stocktokendesk.market.rpc.MarketRpc;
import dev.stocktokendesk.market.rpc.MarketRpcEnvironment;

import static dev.stocktokendesk.RobinhoodChain.MAINNET_ID;

import java.net.URI;
import java.time.Clock;
import java.util.Map;
import java.util.Optional;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.core.env.Environment;
import org.springframework.web.reactive.function.client.WebClient;

@Configuration(proxyBeanMethods = false)
public class MarketTradingConfiguration {
    static final String FORK_PROFILE = "local-fork";
    static final String MAINNET_EXECUTION_PROFILE = "mainnet-execution & !local-fork";
    private static final String FORK_QUOTE_TTL_SECONDS = "FORK_QUOTE_TTL_SECONDS";
    private static final String FORK_QUOTE_MAX_BLOCK_LAG = "FORK_QUOTE_MAX_BLOCK_LAG";
    private static final String MAINNET_QUOTE_TTL_SECONDS = "MAINNET_QUOTE_TTL_SECONDS";
    private static final String MAINNET_QUOTE_MAX_BLOCK_LAG = "MAINNET_QUOTE_MAX_BLOCK_LAG";
    private static final String FORK_RPC_URL = "FORK_RPC_URL";
    private static final String EMPTY_VALUE = "";
    private static final String LOCALHOST = "127.0.0.1";

    @Bean
    V3QuoteService v3QuoteService(Optional<MarketRpc> rpc) {
        return new V3QuoteService(rpc.map(V3Quoter::new).orElse(null));
    }

    @Bean
    V4QuoteService v4QuoteService(Optional<MarketRpc> rpc) {
        return new V4QuoteService(rpc.map(V4Quoter::new).orElse(null));
    }

    @Bean
    QuoteServiceRegistry quoteServiceRegistry(V3QuoteService v3, V4QuoteService v4) {
        return new QuoteServiceRegistry(Map.of(UniswapProtocol.V3, v3, UniswapProtocol.V4, v4));
    }

    @Bean
    QuoteRoutesService quoteRoutesService(Environment env, Optional<MainnetExecutionService> mainnet) {
        return new QuoteRoutesService(env.matchesProfiles(FORK_PROFILE), mainnet.map(MainnetExecutionService::available).orElse(false));
    }

    @Bean
    @Profile(MAINNET_EXECUTION_PROFILE)
    MainnetExecutionService mainnetExecutionService(QuoteServiceRegistry quotes, Environment env,
            Optional<MarketRpc> rpc, WebClient.Builder builder) {
        return new MainnetExecutionService(quotes, policy(env), rpc.orElse(null),
                AccountEligibilityConfiguration.configured(env, builder), Clock.systemUTC());
    }

    @Bean
    @Profile(FORK_PROFILE)
    ForkExecutionService forkExecutionService(QuoteServiceRegistry quotes, Environment env, MarketRpc rpc) {
        return new ForkExecutionService(quotes, rpc, requiredPolicy(env, FORK_QUOTE_TTL_SECONDS, FORK_QUOTE_MAX_BLOCK_LAG));
    }

    @Bean
    MarketRpc marketRpc(Environment env, WebClient.Builder builder) {
        return env.matchesProfiles(FORK_PROFILE) ? forkRpc(env, builder) : mainnetRpc(env, builder);
    }

    private static QuoteExecutionPolicy policy(Environment env) {
        try {
            return new QuoteExecutionPolicy(Integer.parseInt(env.getProperty(MAINNET_QUOTE_TTL_SECONDS)),
                    Integer.parseInt(env.getProperty(MAINNET_QUOTE_MAX_BLOCK_LAG)));
        } catch (IllegalArgumentException invalid) {
            return null;
        }
    }

    private static QuoteExecutionPolicy requiredPolicy(Environment env, String ttlProperty, String lagProperty) {
        return new QuoteExecutionPolicy(env.getRequiredProperty(ttlProperty, Integer.class),
                env.getRequiredProperty(lagProperty, Integer.class));
    }

    private static MarketRpc mainnetRpc(Environment env, WebClient.Builder builder) {
        URI uri = MarketRpc.configuredEndpoint(env.getProperty(MarketRpcEnvironment.ROBINHOOD_RPC_URL, EMPTY_VALUE));
        return uri == null ? null : new MarketRpc(builder, uri, MAINNET_ID);
    }

    private static MarketRpc forkRpc(Environment env, WebClient.Builder builder) {
        URI endpoint = URI.create(env.getRequiredProperty(FORK_RPC_URL));
        if (!HttpScheme.HTTP.matches(endpoint) || !LOCALHOST.equals(endpoint.getHost())) {
            throw new IllegalArgumentException(ExecutionFailureMessages.invalidForkRpcUrl(FORK_RPC_URL, LOCALHOST));
        }
        return new MarketRpc(builder, endpoint, AnvilChain.LOCAL_ID);
    }
}
