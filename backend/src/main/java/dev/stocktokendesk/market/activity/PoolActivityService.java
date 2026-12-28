package dev.stocktokendesk.market.activity;

import static dev.stocktokendesk.RobinhoodChain.MAINNET_ID;

import dev.stocktokendesk.api.ApiFailure;
import dev.stocktokendesk.market.quote.VerifiedRoutes;
import java.io.IOException;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

@Service
final class PoolActivityService {
    private final String snapshotFile;
    private final Clock clock;
    private final GoldskyPoolActivityClient goldskyClient;
    private volatile PoolActivitySnapshot loaded;

    PoolActivityService(@Value("${POOL_ACTIVITY_SNAPSHOT:}") String snapshotFile) {
        this(snapshotFile, Clock.systemUTC(), null);
    }

    @Autowired
    PoolActivityService(@Value("${POOL_ACTIVITY_SNAPSHOT:}") String snapshotFile,
            Optional<GoldskyPoolActivityClient> goldskyClient) {
        this(snapshotFile, Clock.systemUTC(), goldskyClient.orElse(null));
    }

    PoolActivityService(String snapshotFile, Clock clock) {
        this(snapshotFile, clock, null);
    }

    PoolActivityService(String snapshotFile, Clock clock, GoldskyPoolActivityClient goldskyClient) {
        this.snapshotFile = snapshotFile;
        this.clock = clock;
        this.goldskyClient = goldskyClient;
    }

    PoolActivitySnapshot.Window window(int chainId, String token, String window) {
        String address = token.toLowerCase(Locale.ROOT);
        if (chainId != MAINNET_ID || !PoolActivitySnapshot.ADDRESS.matcher(address).matches()) {
            throw new ApiFailure(HttpStatus.BAD_REQUEST, "INVALID_TOKEN", "Unsupported market identity", "activity.identity", null);
        }
        int hours = switch (window) {
            case "24h" -> PoolActivitySnapshot.HOURS_PER_DAY;
            case "7d" -> PoolActivitySnapshot.HOURS_PER_WEEK;
            default -> throw new ApiFailure(HttpStatus.BAD_REQUEST, "INVALID_WINDOW", "Choose 24h or 7d", "activity.window", null);
        };
        if (goldskyClient != null) {
            return liveWindow(chainId, address, window, hours);
        }
        PoolActivitySnapshot current = loaded;
        return (current != null ? current : load()).select(address, window, hours, clock.instant());
    }

    private PoolActivitySnapshot.Window liveWindow(int chainId, String address, String window, int hours) {
        Instant end = clock.instant().truncatedTo(ChronoUnit.HOURS);
        Instant start = end.minusSeconds((long) hours * PoolActivitySnapshot.HOUR_SECONDS);
        List<String> poolIds = VerifiedRoutes.REGISTRY.forStock(chainId, address).stream()
                .map(route -> route.poolId().toLowerCase(Locale.ROOT)).toList();
        PoolActivityQuery query = new PoolActivityQuery(chainId, address, poolIds, start, end,
                PoolActivitySnapshot.HOUR_SECONDS);
        Set<String> reviewedPoolIds = poolIds.stream().collect(Collectors.toUnmodifiableSet());
        try {
            GoldskyPoolActivityResult result = goldskyClient.fetch(query);
            return GoldskyPoolActivityAdapter.adapt(query, result, clock.instant(), reviewedPoolIds);
        } catch (IOException | RuntimeException failure) {
            throw new ApiFailure(HttpStatus.SERVICE_UNAVAILABLE, "POOL_ACTIVITY_UNAVAILABLE",
                    "Pool activity provider unavailable", "activity.goldsky", failure);
        }
    }

    private synchronized PoolActivitySnapshot load() {
        if (loaded != null) return loaded;
        try (InputStream input = snapshotFile.isBlank() ? getClass().getResourceAsStream("/trading/pool-activity.json.gz")
                : Files.newInputStream(Path.of(snapshotFile))) {
            if (input == null) throw new IOException("Activity evidence not installed");
            VerifiedRoutes.Metadata anchor = VerifiedRoutes.metadata();
            loaded = PoolActivitySnapshot.read(input, anchor);
            return loaded;
        } catch (IOException | RuntimeException failure) {
            throw new ApiFailure(HttpStatus.SERVICE_UNAVAILABLE, "POOL_ACTIVITY_UNAVAILABLE",
                    "Pool activity evidence unavailable", "activity.snapshot", failure);
        }
    }
}
