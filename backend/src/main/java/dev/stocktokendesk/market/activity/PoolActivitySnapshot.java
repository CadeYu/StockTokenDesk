package dev.stocktokendesk.market.activity;

import static dev.stocktokendesk.RobinhoodChain.MAINNET_ID;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.MapperFeature;
import com.fasterxml.jackson.databind.json.JsonMapper;
import dev.stocktokendesk.market.quote.VerifiedRoute;
import dev.stocktokendesk.market.quote.VerifiedRoutes;
import dev.stocktokendesk.market.MarketIdentity;
import dev.stocktokendesk.market.PoolIdentity;
import java.io.IOException;
import java.io.InputStream;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.zip.GZIPInputStream;

final class PoolActivitySnapshot {
    static final int HOURS_PER_WEEK = PoolActivityWindow.WEEK.hours();
    static final int HOUR_SECONDS = Math.toIntExact(PoolActivityDefaults.BUCKET_DURATION.getSeconds());
    static final String SOURCE = PoolActivitySource.STATIC_SNAPSHOT.key();
    private static final JsonMapper JSON = JsonMapper.builder().enable(JsonParser.Feature.STRICT_DUPLICATE_DETECTION)
            .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS, DeserializationFeature.FAIL_ON_NULL_FOR_PRIMITIVES).disable(MapperFeature.ALLOW_COERCION_OF_SCALARS)
            .disable(DeserializationFeature.ACCEPT_FLOAT_AS_INT).build();

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Capture(int chainId, String endTime, int bucketSeconds, List<Boolean> coverage, List<Series> pools,
                   Source source) {}
    @JsonIgnoreProperties(ignoreUnknown = true)
    record Source(long inventoryEndBlock, String inventoryEndBlockHash, String inventoryEndTime) {}
    @JsonIgnoreProperties(ignoreUnknown = true)
    record Series(String token, String poolId, List<String> volumeRaw, List<Integer> swapCount) {}
    record Pool(String poolId, List<String> volumeRaw, List<Integer> swapCount) {}
    record Window(int chainId, String token, String window, String startTime, String endTime, int bucketSeconds,
                  List<Boolean> coverage, List<Pool> pools, String source, String lastIndexedAt, String lastSyncedAt,
                  String indexedThroughBlock, String freshnessBasis, PoolActivityStatus status) {}

    private final Clock clock;
    private final Instant end;
    private final List<Boolean> coverage;
    private final Map<String, List<Series>> byToken = new HashMap<>();

    static PoolActivitySnapshot read(InputStream input, VerifiedRoutes.Metadata anchor) throws IOException {
        try (InputStream source = new GZIPInputStream(input)) {
            Capture capture = JSON.readValue(source, Capture.class);
            require(capture.source() != null && capture.source().inventoryEndBlock() == anchor.cutoffBlock()
                    && anchor.cutoffBlockHash().equals(capture.source().inventoryEndBlockHash())
                    && Instant.parse(anchor.cutoffTime()).equals(Instant.parse(capture.source().inventoryEndTime()))
                    && !Instant.parse(capture.endTime()).isAfter(Instant.parse(capture.source().inventoryEndTime())));
            for (Series series : capture.pools()) {
                boolean knownPool = false;
                for (VerifiedRoute route : VerifiedRoutes.REGISTRY.forStock(MAINNET_ID, series.token())) {
                    if (route.poolId().equals(series.poolId())) {
                        knownPool = true;
                        break;
                    }
                }
                require(knownPool);
            }
            return new PoolActivitySnapshot(capture);
        }
    }

    PoolActivitySnapshot(Capture data) {
        this(data, Clock.systemUTC());
    }

    PoolActivitySnapshot(Capture data, Clock clock) {
        this.clock = clock;
        end = Instant.parse(data.endTime());
        require(data.chainId() == MAINNET_ID && data.bucketSeconds() == HOUR_SECONDS
                && end.truncatedTo(ChronoUnit.HOURS).equals(end));
        coverage = List.copyOf(data.coverage());
        require(coverage.size() == HOURS_PER_WEEK);
        Set<String> seen = new HashSet<>();
        for (Series series : data.pools()) {
            require(MarketIdentity.isTokenAddress(series.token()) && PoolIdentity.isPoolId(series.poolId())
                    && seen.add(series.poolId()) && series.volumeRaw().size() == HOURS_PER_WEEK
                    && series.swapCount().size() == HOURS_PER_WEEK);
            for (int i = 0; i < HOURS_PER_WEEK; i++) {
                int count = series.swapCount().get(i);
                String raw = series.volumeRaw().get(i);
                require(count >= PoolActivityFormats.ZERO_SWAP_COUNT
                        && PoolActivityFormats.RAW_AMOUNT.matcher(raw).matches()
                        && (count > PoolActivityFormats.ZERO_SWAP_COUNT || raw.equals(PoolActivityFormats.ZERO_RAW_AMOUNT))
                        && (coverage.get(i) || count == PoolActivityFormats.ZERO_SWAP_COUNT));
            }
            byToken.computeIfAbsent(series.token(), ignored -> new ArrayList<>()).add(series);
        }
    }

    Window select(String address, String window, int hours) {
        return select(address, window, hours, clock.instant());
    }

    Window select(String address, String window, int hours, Instant now) {
        int start = HOURS_PER_WEEK - hours;
        List<Pool> result = new ArrayList<>();
        for (Series series : byToken.getOrDefault(address, List.of())) {
            List<Integer> counts = series.swapCount().subList(start, HOURS_PER_WEEK);
            boolean hasSwap = false;
            for (Integer count : counts) {
                if (count > PoolActivityFormats.ZERO_SWAP_COUNT) {
                    hasSwap = true;
                    break;
                }
            }
            if (hasSwap) {
                result.add(new Pool(series.poolId(), series.volumeRaw().subList(start, HOURS_PER_WEEK), counts));
            }
        }
        PoolActivityStatus status = result.isEmpty() ? PoolActivityStatus.EMPTY
                : now.isAfter(end.plus(PoolActivityDefaults.STALE_AFTER)) ? PoolActivityStatus.STALE : PoolActivityStatus.AVAILABLE;
        Duration selectedDuration = PoolActivityDefaults.BUCKET_DURATION.multipliedBy(hours);
        return new Window(MAINNET_ID, address, window, end.minus(selectedDuration).toString(),
                end.toString(), HOUR_SECONDS, coverage.subList(start, HOURS_PER_WEEK), result, SOURCE, end.toString(),
                end.toString(), Long.toString(PoolActivityDefaults.NO_INDEXED_BLOCK), PoolActivityFreshnessBasis.STATIC_SNAPSHOT.name(), status);
    }

    private static void require(boolean valid) {
        if (!valid) throw new IllegalArgumentException(PoolActivityValidationMessages.INVALID_SNAPSHOT);
    }
}
