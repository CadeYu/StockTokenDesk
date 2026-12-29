package dev.stocktokendesk.market.quote;

import dev.stocktokendesk.api.ApiErrorCode;
import static dev.stocktokendesk.RobinhoodChain.MAINNET_ID;

import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.MapperFeature;
import com.fasterxml.jackson.databind.json.JsonMapper;
import dev.stocktokendesk.api.ApiFailure;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.zip.GZIPInputStream;
import org.springframework.http.HttpStatus;

public final class VerifiedRoutes {
    private static final JsonMapper JSON = JsonMapper.builder().enable(JsonParser.Feature.STRICT_DUPLICATE_DETECTION)
            .disable(MapperFeature.ALLOW_COERCION_OF_SCALARS).disable(DeserializationFeature.ACCEPT_FLOAT_AS_INT)
            .enable(DeserializationFeature.FAIL_ON_NULL_FOR_PRIMITIVES, DeserializationFeature.FAIL_ON_TRAILING_TOKENS).build();
    public static final VerifiedRoutes EXECUTION = loadExecution();
    private static final Inventory INVENTORY = loadInventory();
    public static final VerifiedRoutes REGISTRY = new VerifiedRoutes(INVENTORY.routes());

    public record Metadata(long cutoffBlock, String cutoffBlockHash, String cutoffTime) {}
    private record Inventory(Metadata metadata, List<VerifiedRoute> routes) {}

    public static Metadata metadata() { return INVENTORY.metadata(); }

    private static VerifiedRoutes loadExecution() {
        try (InputStream input = resource("verified-routes.json")) {
            return new VerifiedRoutes(input);
        } catch (IOException failure) {
            throw new IllegalStateException("Invalid execution whitelist", failure);
        }
    }

    private static Inventory loadInventory() {
        try (InputStream input = new GZIPInputStream(resource("rhj-usdg-pools.json.gz"))) {
            return JSON.readValue(input, Inventory.class);
        } catch (IOException failure) {
            throw new IllegalStateException("Invalid RHJ/USDG pool inventory", failure);
        }
    }

    private static InputStream resource(String filename) throws IOException {
        InputStream input = VerifiedRoutes.class.getResourceAsStream("/trading/" + filename);
        if (input == null) throw new IOException("Missing trading/" + filename);
        return input;
    }

    private final Map<String, VerifiedRoute> pools = new HashMap<>();
    private final Map<String, List<VerifiedRoute>> stocks = new HashMap<>();

    public VerifiedRoutes(InputStream input) throws IOException {
        this(List.of(JSON.readValue(input, VerifiedRoute[].class)));
    }

    private VerifiedRoutes(List<VerifiedRoute> entries) {
        Map<String, QuoteTerms.Asset> assets = new HashMap<>();
        for (VerifiedRoute route : entries) {
            if (pools.putIfAbsent(route.poolId(), route) != null) {
                throw new IllegalArgumentException("Duplicate pool: " + route.poolId());
            }
            for (QuoteTerms.Asset asset : List.of(route.stock(), route.settlement())) {
                if (!asset.equals(assets.computeIfAbsent(asset.address(), key -> asset))) {
                    throw new IllegalArgumentException("Conflicting asset metadata: " + asset.address());
                }
            }
            List<VerifiedRoute> matches = stocks.computeIfAbsent(route.stock().address(), key -> new ArrayList<>());
            if (!matches.isEmpty() && !route.settlement().equals(matches.getFirst().settlement())) {
                throw new IllegalArgumentException("Quote routes must share one settlement asset per stock");
            }
            matches.add(route);
        }
        stocks.replaceAll((key, routes) -> List.copyOf(routes));
    }

    boolean contains(VerifiedRoute route) { return route.equals(pools.get(route.poolId())); }

    public List<VerifiedRoute> forStock(int chainId, String address) {
        return chainId == MAINNET_ID
                ? stocks.getOrDefault(address.toLowerCase(Locale.ROOT), List.of()) : List.of();
    }

    public VerifiedRoute forPool(int chainId, String protocol, String pool) {
        UniswapProtocol version;
        try {
            version = UniswapProtocol.parse(protocol);
        } catch (IllegalArgumentException invalid) {
            throw new ApiFailure(HttpStatus.BAD_REQUEST, ApiErrorCode.UNSUPPORTED_PROTOCOL.value(), QuoteMessages.UNSUPPORTED_PROTOCOL, QuoteDiagnostics.UNSUPPORTED_PROTOCOL, null);
        }
        return forPool(chainId, version, pool);
    }

    public VerifiedRoute forPool(int chainId, UniswapProtocol protocol, String pool) {
        if (!protocol.accepts(pool)) {
            throw new ApiFailure(HttpStatus.BAD_REQUEST, ApiErrorCode.INVALID_POOL.value(), QuoteMessages.INVALID_POOL_IDENTITY, QuoteDiagnostics.INVALID_POOL, null);
        }
        VerifiedRoute route = pools.get(pool.toLowerCase(Locale.ROOT));
        if (route == null || route.chainId() != chainId || route.protocol() != protocol) {
            throw new ApiFailure(HttpStatus.NOT_FOUND, ApiErrorCode.UNSUPPORTED_POOL.value(), QuoteMessages.UNSUPPORTED_POOL, QuoteDiagnostics.UNSUPPORTED_POOL, null);
        }
        return route;
    }
}
