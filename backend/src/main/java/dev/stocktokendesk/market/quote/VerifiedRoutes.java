package dev.stocktokendesk.market.quote;

import dev.stocktokendesk.api.ApiFailure;
import java.util.ArrayList;

import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.MapperFeature;
import com.fasterxml.jackson.databind.json.JsonMapper;
import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import org.springframework.http.HttpStatus;

public final class VerifiedRoutes {
    public static final VerifiedRoutes EXECUTION = fromClasspath("verified-routes.json");
    public static final VerifiedRoutes REGISTRY = withCatalogPreviews();

    private static VerifiedRoutes withCatalogPreviews() {
        ArrayList<VerifiedRoute> combined = new java.util.ArrayList<>(EXECUTION.routes);
        for (String file : List.of("catalog-v3-previews.json", "catalog-v4-previews.json")) {
            for (VerifiedRoute route : fromClasspath(file).routes) {
                if (EXECUTION.forStock(route.chainId(), route.stock().address()).isEmpty()) combined.add(route);
            }
        }
        return new VerifiedRoutes(combined);
    }
    private final List<VerifiedRoute> routes;

    private static VerifiedRoutes fromClasspath(String file) {
        try (InputStream input = VerifiedRoutes.class.getResourceAsStream("/trading/" + file)) {
            return new VerifiedRoutes(input);
        } catch (IOException e) {
            throw new IllegalStateException("Invalid trading/" + file, e);
        }
    }

    public VerifiedRoutes(InputStream input) throws IOException {
        this(read(input));
    }

    private static List<VerifiedRoute> read(InputStream input) throws IOException {
        JsonMapper mapper = JsonMapper.builder().enable(JsonParser.Feature.STRICT_DUPLICATE_DETECTION)
                .disable(MapperFeature.ALLOW_COERCION_OF_SCALARS).disable(DeserializationFeature.ACCEPT_FLOAT_AS_INT)
                .enable(DeserializationFeature.FAIL_ON_NULL_FOR_PRIMITIVES, DeserializationFeature.FAIL_ON_TRAILING_TOKENS).build();
        return List.of(mapper.readValue(input, VerifiedRoute[].class));
    }

    private VerifiedRoutes(List<VerifiedRoute> entries) {
        routes = List.copyOf(entries);
        HashSet<String> pools = new HashSet<String>();
        HashMap<String,QuoteTerms.Asset> assets = new HashMap<String, QuoteTerms.Asset>();
        HashMap<String,QuoteTerms.Asset> settlements = new HashMap<String, QuoteTerms.Asset>();
        for (VerifiedRoute route : routes) {
            if (!pools.add(route.poolId())) throw new IllegalArgumentException("Duplicate pool: " + route.poolId());
            for (QuoteTerms.Asset asset : List.of(route.stock(), route.settlement())) {
                if (!asset.equals(assets.computeIfAbsent(asset.address(), key -> asset))) {
                    throw new IllegalArgumentException("Conflicting asset metadata: " + asset.address());
                }
            }
            if (!route.settlement().equals(settlements.computeIfAbsent(route.stock().address(), key -> route.settlement()))) {
                throw new IllegalArgumentException("Quote routes must share one settlement asset per stock");
            }
        }
    }

    public List<VerifiedRoute> forStock(int chainId, String address) {
        return routes.stream().filter(r -> r.chainId() == chainId && r.stock().address().equalsIgnoreCase(address)).toList();
    }

    public VerifiedRoute forPool(int chainId, String protocol, String pool) {
        UniswapProtocol version;
        try {
            version = UniswapProtocol.parse(protocol);
        } catch (IllegalArgumentException invalid) {
            throw new ApiFailure(HttpStatus.BAD_REQUEST, "UNSUPPORTED_PROTOCOL", "Unsupported protocol", "route.protocol.unsupported", null);
        }
        return forPool(chainId, version, pool);
    }

    public VerifiedRoute forPool(int chainId, UniswapProtocol protocol, String pool) {
        if (!protocol.accepts(pool)) {
            throw new ApiFailure(HttpStatus.BAD_REQUEST, "INVALID_POOL", "Invalid pool identity", "route.pool.invalid", null);
        }
        return routes.stream().filter(r -> r.chainId() == chainId && r.protocol() == protocol && r.poolId().equalsIgnoreCase(pool))
                .findFirst().orElseThrow(() -> new ApiFailure(HttpStatus.NOT_FOUND, "UNSUPPORTED_POOL", "Unsupported pool", "route.pool.unsupported", null));
    }
}
