package dev.stocktokendesk.market.activity;

import static dev.stocktokendesk.RobinhoodChain.MAINNET_ID;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.MapperFeature;
import com.fasterxml.jackson.databind.json.JsonMapper;
import dev.stocktokendesk.market.quote.VerifiedRoute;
import dev.stocktokendesk.market.quote.VerifiedRoutes;
import java.io.IOException;
import java.io.InputStream;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.zip.GZIPInputStream;

final class PoolActivitySnapshot {
    static final int HOURS_PER_DAY = 24;
    static final int HOURS_PER_WEEK = 7 * HOURS_PER_DAY;
    static final int HOUR_SECONDS = 3600;
    static final Duration STALE_AFTER = Duration.ofHours(2);
    static final String SOURCE = PoolActivitySource.STATIC_SNAPSHOT.key();
    static final Pattern ADDRESS = Pattern.compile("0x[0-9a-f]{40}");
    private static final Pattern POOL = Pattern.compile("0x(?:[0-9a-f]{40}|[0-9a-f]{64})");
    private static final Pattern RAW = Pattern.compile("0|[1-9][0-9]{0,99}");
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
        end = Instant.parse(data.endTime());
        require(data.chainId() == MAINNET_ID && data.bucketSeconds() == HOUR_SECONDS
                && end.getEpochSecond() % HOUR_SECONDS == 0 && end.getNano() == 0);
        coverage = List.copyOf(data.coverage());
        require(coverage.size() == HOURS_PER_WEEK);
        Set<String> seen = new HashSet<>();
        for (Series series : data.pools()) {
            require(ADDRESS.matcher(series.token()).matches() && POOL.matcher(series.poolId()).matches()
                    && seen.add(series.poolId()) && series.volumeRaw().size() == HOURS_PER_WEEK
                    && series.swapCount().size() == HOURS_PER_WEEK);
            for (int i = 0; i < HOURS_PER_WEEK; i++) {
                int count = series.swapCount().get(i);
                String raw = series.volumeRaw().get(i);
                require(count >= 0 && RAW.matcher(raw).matches() && (count > 0 || raw.equals("0")) && (coverage.get(i) || count == 0));
            }
            byToken.computeIfAbsent(series.token(), ignored -> new ArrayList<>()).add(series);
        }
    }

    Window select(String address, String window, int hours) {
        return select(address, window, hours, Clock.systemUTC().instant());
    }

    Window select(String address, String window, int hours, Instant now) {
        int start = HOURS_PER_WEEK - hours;
        List<Pool> result = new ArrayList<>();
        for (Series series : byToken.getOrDefault(address, List.of())) {
            List<Integer> counts = series.swapCount().subList(start, HOURS_PER_WEEK);
            boolean hasSwap = false;
            for (Integer count : counts) {
                if (count > 0) {
                    hasSwap = true;
                    break;
                }
            }
            if (hasSwap) {
                result.add(new Pool(series.poolId(), series.volumeRaw().subList(start, HOURS_PER_WEEK), counts));
            }
        }
        PoolActivityStatus status = result.isEmpty() ? PoolActivityStatus.EMPTY
                : now.isAfter(end.plus(STALE_AFTER)) ? PoolActivityStatus.STALE : PoolActivityStatus.AVAILABLE;
        return new Window(MAINNET_ID, address, window, end.minusSeconds((long) hours * HOUR_SECONDS).toString(),
                end.toString(), HOUR_SECONDS, coverage.subList(start, HOURS_PER_WEEK), result, SOURCE, end.toString(),
                end.toString(), Long.toString(0L), PoolActivityFreshnessBasis.STATIC_SNAPSHOT.name(), status);
    }

    private static void require(boolean valid) {
        if (!valid) throw new IllegalArgumentException("Invalid pool activity snapshot");
    }
}
