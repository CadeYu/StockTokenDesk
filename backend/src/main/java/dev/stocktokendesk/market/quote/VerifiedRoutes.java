package dev.stocktokendesk.market.quote;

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
import org.springframework.web.server.ResponseStatusException;

public final class VerifiedRoutes {
    public static final VerifiedRoutes REGISTRY = fromClasspath();
    private final List<VerifiedRoute> routes;

    private static VerifiedRoutes fromClasspath() {
        try (var input = VerifiedRoutes.class.getResourceAsStream("/trading/verified-routes.json")) {
            return new VerifiedRoutes(input);
        } catch (IOException e) {
            throw new IllegalStateException("Invalid trading/verified-routes.json", e);
        }
    }

    public VerifiedRoutes(InputStream input) throws IOException {
        var mapper = JsonMapper.builder().enable(JsonParser.Feature.STRICT_DUPLICATE_DETECTION)
                .disable(MapperFeature.ALLOW_COERCION_OF_SCALARS).disable(DeserializationFeature.ACCEPT_FLOAT_AS_INT)
                .enable(DeserializationFeature.FAIL_ON_NULL_FOR_PRIMITIVES, DeserializationFeature.FAIL_ON_TRAILING_TOKENS).build();
        routes = List.of(mapper.readValue(input, VerifiedRoute[].class));
        var pools = new HashSet<String>();
        var assets = new HashMap<String, QuoteTerms.Asset>();
        var settlements = new HashMap<String, QuoteTerms.Asset>();
        for (var route : routes) {
            if (!pools.add(route.poolId())) throw new IllegalArgumentException("Duplicate pool: " + route.poolId());
            for (var asset : List.of(route.stock(), route.settlement())) {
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
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unsupported protocol");
        }
        return forPool(chainId, version, pool);
    }

    public VerifiedRoute forPool(int chainId, UniswapProtocol protocol, String pool) {
        if (!protocol.accepts(pool)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid pool identity");
        }
        return routes.stream().filter(r -> r.chainId() == chainId && r.protocol() == protocol && r.poolId().equalsIgnoreCase(pool))
                .findFirst().orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Unsupported pool"));
    }
}
