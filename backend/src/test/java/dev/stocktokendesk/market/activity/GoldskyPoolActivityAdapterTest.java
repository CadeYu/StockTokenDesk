package dev.stocktokendesk.market.activity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.Instant;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class GoldskyPoolActivityAdapterTest {
    private static final String TOKEN = "0x" + "1".repeat(40);
    private static final String POOL = "0x" + "a".repeat(64);
    private static final PoolActivityQuery QUERY = new PoolActivityQuery(4663, TOKEN, List.of(POOL),
            Instant.parse("2026-12-24T00:00:00Z"), Instant.parse("2026-12-25T00:00:00Z"), 3600);

    @Test
    void mapsProviderResultToTheApplicationWindowWithoutLosingRawAmounts() {
        GoldskyPoolActivityResult result = new GoldskyPoolActivityResult("GOLDSKY", 145631520,
                Instant.parse("2026-12-24T23:59:00Z"), List.of(pool(24)),
                Collections.nCopies(24, true));

        PoolActivitySnapshot.Window window = GoldskyPoolActivityAdapter.adapt(QUERY, result,
                Instant.parse("2026-12-25T00:00:00Z"), Set.of(POOL));

        assertEquals("24h", window.window());
        assertEquals("GOLDSKY", window.source());
        assertEquals(PoolActivityStatus.AVAILABLE, window.status());
        assertEquals(POOL, window.pools().getFirst().poolId());
        assertEquals("9007199254740993", window.pools().getFirst().volumeRaw().getFirst());
    }

    @Test
    void marksProviderDataStaleFromTheProviderIndexTime() {
        GoldskyPoolActivityResult result = new GoldskyPoolActivityResult("GOLDSKY", 145631520,
                Instant.parse("2026-12-24T20:00:00Z"), List.of(pool(24)),
                Collections.nCopies(24, true));

        PoolActivitySnapshot.Window window = GoldskyPoolActivityAdapter.adapt(QUERY, result,
                Instant.parse("2026-12-24T23:00:01Z"), Set.of(POOL));

        assertEquals(PoolActivityStatus.STALE, window.status());
    }

    @Test
    void rejectsUnknownPoolsAndMismatchedBucketCount() {
        GoldskyPoolActivityResult unknownPool = new GoldskyPoolActivityResult("GOLDSKY", 1,
                Instant.parse("2026-12-24T23:59:00Z"), List.of(pool(24)),
                Collections.nCopies(24, true));
        assertThrows(IllegalArgumentException.class, () -> GoldskyPoolActivityAdapter.adapt(QUERY, unknownPool,
                Instant.parse("2026-12-25T00:00:00Z"), Set.of("0x" + "b".repeat(64))));

        GoldskyPoolActivityResult wrongCoverage = new GoldskyPoolActivityResult("GOLDSKY", 1,
                Instant.parse("2026-12-24T23:59:00Z"), List.of(), Collections.nCopies(23, true));
        assertThrows(IllegalArgumentException.class, () -> GoldskyPoolActivityAdapter.adapt(QUERY, wrongCoverage,
                Instant.parse("2026-12-25T00:00:00Z"), Set.of()));
    }

    private static GoldskyPoolActivityResult.Pool pool(int size) {
        List<String> volume = Collections.nCopies(size, "0");
        List<Integer> swaps = Collections.nCopies(size, 0);
        volume = new java.util.ArrayList<>(volume);
        swaps = new java.util.ArrayList<>(swaps);
        volume.set(0, "9007199254740993");
        swaps.set(0, 1);
        return new GoldskyPoolActivityResult.Pool(POOL, volume, swaps);
    }
}
