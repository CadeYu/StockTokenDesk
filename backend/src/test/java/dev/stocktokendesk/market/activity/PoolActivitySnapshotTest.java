package dev.stocktokendesk.market.activity;

import dev.stocktokendesk.api.ApiFailure;
import dev.stocktokendesk.market.quote.VerifiedRoutes;
import java.io.InputStream;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class PoolActivitySnapshotTest {
    private static final String STOCK = "0x" + "1".repeat(40);
    private static final String OTHER = "0x" + "2".repeat(40);
    private static final String POOL = "0x" + "3".repeat(64);

    @Test void windowsUseTheSameHourBoundaryAndPreservePrecisionAndGaps() {
        List<Boolean> coverage = new ArrayList<>(Collections.nCopies(168, true));
        coverage.set(145, false);
        List<String> volumes = new ArrayList<>(Collections.nCopies(168, "0"));
        List<Integer> counts = new ArrayList<>(Collections.nCopies(168, 0));
        counts.set(143, 2);
        volumes.set(143, "252");
        counts.set(144, 1);
        volumes.set(144, "9007199254740993");
        PoolActivitySnapshot.Series row = new PoolActivitySnapshot.Series(STOCK, POOL, volumes, counts);
        PoolActivitySnapshot snapshot = new PoolActivitySnapshot(new PoolActivitySnapshot.Capture(4663,
                "2026-12-20T00:00:00Z", 3600, coverage, List.of(row), null));
        PoolActivitySnapshot.Window day = snapshot.select(STOCK, "24h", 24, Instant.parse("2026-12-20T01:00:00Z"));
        assertEquals("2026-12-19T00:00:00Z", day.startTime());
        assertEquals("STATIC_SNAPSHOT", day.source());
        assertEquals("STATIC_SNAPSHOT", day.freshnessBasis());
        assertEquals("2026-12-20T00:00:00Z", day.lastIndexedAt());
        assertEquals(PoolActivityStatus.AVAILABLE, day.status());
        assertEquals(24, day.coverage().size());
        assertFalse(day.coverage().get(1));
        assertEquals("9007199254740993", day.pools().getFirst().volumeRaw().getFirst());
        assertEquals(2, snapshot.select(STOCK, "7d", 168).pools().getFirst().swapCount().get(143));
        PoolActivitySnapshot.Window empty = snapshot.select(OTHER, "24h", 24, Instant.parse("2026-12-20T01:00:00Z"));
        assertTrue(empty.pools().isEmpty());
        assertEquals(PoolActivityStatus.EMPTY, empty.status());
        assertThrows(IllegalArgumentException.class, () -> new PoolActivitySnapshot(new PoolActivitySnapshot.Capture(
                4663, day.endTime(), 3600, coverage, List.of(row, row), null)));
    }

    @Test void bundledEvidenceMatchesInventoryAndRejectsAnotherAnchor() throws Exception {
        VerifiedRoutes.Metadata anchor = VerifiedRoutes.metadata();
        String resource = "/trading/pool-activity.json.gz";
        try (InputStream input = getClass().getResourceAsStream(resource)) {
            assertNotNull(input);
            PoolActivitySnapshot snapshot = PoolActivitySnapshot.read(input, anchor);
            assertTrue(snapshot.select(STOCK, "7d", 168).coverage().contains(true));
        }
        try (InputStream input = getClass().getResourceAsStream(resource)) {
            VerifiedRoutes.Metadata wrong = new VerifiedRoutes.Metadata(anchor.cutoffBlock() + 1,
                    anchor.cutoffBlockHash(), anchor.cutoffTime());
            assertThrows(IllegalArgumentException.class, () -> PoolActivitySnapshot.read(input, wrong));
        }
    }

    @Test void serviceDependsOnActivityProviderContract() {
        PoolActivityProvider provider = query -> new PoolActivityResult("TEST_PROVIDER", 1,
                Instant.parse("2026-12-24T23:00:00Z"), List.of());
        PoolActivityService service = new PoolActivityService("/no/such/activity/snapshot",
                java.time.Clock.fixed(Instant.parse("2026-12-25T00:00:00Z"), java.time.ZoneOffset.UTC), provider);

        PoolActivitySnapshot.Window result = service.window(4663,
                "0xf0c4bf4c582cb3836e98394b1d4e7b7281101be8", "24h");

        assertEquals("TEST_PROVIDER", result.source());
        assertEquals(PoolActivityStatus.EMPTY, result.status());
    }

    @Test void unavailableSnapshotNeverBecomesEmptySuccess() {
        PoolActivityService unavailable = new PoolActivityService("/no/such/activity/snapshot");
        assertEquals(503, assertThrows(ApiFailure.class, () -> unavailable.window(4663, STOCK, "24h")).getStatusCode().value());
        assertEquals(400, assertThrows(ApiFailure.class, () -> unavailable.window(4663, STOCK, "1y")).getStatusCode().value());
    }
}
