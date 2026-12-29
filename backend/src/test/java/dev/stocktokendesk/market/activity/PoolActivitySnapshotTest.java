package dev.stocktokendesk.market.activity;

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
        int primaryBucket = PoolActivitySnapshot.HOURS_PER_WEEK - 25;
        int secondaryBucket = PoolActivitySnapshot.HOURS_PER_WEEK - 24;
        List<Boolean> coverage = new ArrayList<>(Collections.nCopies(PoolActivitySnapshot.HOURS_PER_WEEK, true));
        coverage.set(PoolActivitySnapshot.HOURS_PER_WEEK - 23, false);
        List<String> volumes = new ArrayList<>(Collections.nCopies(PoolActivitySnapshot.HOURS_PER_WEEK, "0"));
        List<Integer> counts = new ArrayList<>(Collections.nCopies(PoolActivitySnapshot.HOURS_PER_WEEK, 0));
        counts.set(primaryBucket, 2);
        volumes.set(primaryBucket, "252");
        counts.set(secondaryBucket, 1);
        volumes.set(secondaryBucket, "9007199254740993");
        PoolActivitySnapshot.Series row = new PoolActivitySnapshot.Series(STOCK, POOL, volumes, counts);
        PoolActivitySnapshot snapshot = new PoolActivitySnapshot(new PoolActivitySnapshot.Capture(4663,
                "2026-12-20T00:00:00Z", PoolActivitySnapshot.HOUR_SECONDS, coverage, List.of(row), null));
        PoolActivitySnapshot.Window day = snapshot.select(STOCK, "24h", 24, Instant.parse("2026-12-20T01:00:00Z"));
        assertEquals("2026-12-19T00:00:00Z", day.startTime());
        assertEquals("STATIC_SNAPSHOT", day.source());
        assertEquals("STATIC_SNAPSHOT", day.freshnessBasis());
        assertEquals("2026-12-20T00:00:00Z", day.lastIndexedAt());
        assertEquals(PoolActivityStatus.AVAILABLE, day.status());
        assertEquals(24, day.coverage().size());
        assertFalse(day.coverage().get(1));
        assertEquals("9007199254740993", day.pools().getFirst().volumeRaw().getFirst());
        assertEquals(2, snapshot.select(STOCK, "7d", PoolActivitySnapshot.HOURS_PER_WEEK).pools().getFirst().swapCount().get(primaryBucket));
        PoolActivitySnapshot.Window empty = snapshot.select(OTHER, "24h", 24, Instant.parse("2026-12-20T01:00:00Z"));
        assertTrue(empty.pools().isEmpty());
        assertEquals(PoolActivityStatus.EMPTY, empty.status());
        assertThrows(IllegalArgumentException.class, () -> new PoolActivitySnapshot(new PoolActivitySnapshot.Capture(
                4663, day.endTime(), PoolActivitySnapshot.HOUR_SECONDS, coverage, List.of(row, row), null)));
    }

    @Test void bundledEvidenceMatchesInventoryAndRejectsAnotherAnchor() throws Exception {
        VerifiedRoutes.Metadata anchor = VerifiedRoutes.metadata();
        String resource = "/trading/pool-activity.json.gz";
        try (InputStream input = getClass().getResourceAsStream(resource)) {
            assertNotNull(input);
            PoolActivitySnapshot snapshot = PoolActivitySnapshot.read(input, anchor);
            assertTrue(snapshot.select(STOCK, "7d", PoolActivitySnapshot.HOURS_PER_WEEK).coverage().contains(true));
        }
        try (InputStream input = getClass().getResourceAsStream(resource)) {
            VerifiedRoutes.Metadata wrong = new VerifiedRoutes.Metadata(anchor.cutoffBlock() + 1,
                    anchor.cutoffBlockHash(), anchor.cutoffTime());
            assertThrows(IllegalArgumentException.class, () -> PoolActivitySnapshot.read(input, wrong));
        }
    }


}
