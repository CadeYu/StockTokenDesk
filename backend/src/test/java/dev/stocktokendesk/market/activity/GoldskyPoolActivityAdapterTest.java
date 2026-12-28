package dev.stocktokendesk.market.activity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.Instant;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class GoldskyPoolActivityAdapterTest {
    private static final String TOKEN = "0x" + "1".repeat(40);
    private static final String POOL = "0x" + "a".repeat(64);
    private static final PoolActivityQuery QUERY = new PoolActivityQuery(4663, TOKEN, List.of(POOL),
            Instant.parse("2026-12-24T00:00:00Z"), Instant.parse("2026-12-25T00:00:00Z"), 3600);

    @Test
    void aggregatesStandardSwapEntitiesWithoutLosingRawAmounts() {
        GoldskyPoolActivityResult result = new GoldskyPoolActivityResult("GOLDSKY", 145631520,
                Instant.parse("2026-12-25T00:00:00Z"), List.of(
                        swap("0xswap-1", "2026-12-24T00:10:00Z", "9007199254740993"),
                        swap("0xswap-2", "2026-12-24T00:20:00Z", "7")));

        PoolActivitySnapshot.Window window = GoldskyPoolActivityAdapter.adapt(QUERY, result,
                Instant.parse("2026-12-25T00:00:00Z"), Set.of(POOL));

        assertEquals("24h", window.window());
        assertEquals("GOLDSKY", window.source());
        assertEquals(PoolActivityStatus.AVAILABLE, window.status());
        assertEquals(POOL, window.pools().getFirst().poolId());
        assertEquals("9007199254741000", window.pools().getFirst().volumeRaw().getFirst());
        assertEquals(2, window.pools().getFirst().swapCount().getFirst());
        assertEquals(24, window.coverage().size());
        assertEquals(24, window.coverage().stream().filter(Boolean::booleanValue).count());
    }

    @Test
    void marksProviderDataStaleFromTheProviderIndexTime() {
        GoldskyPoolActivityResult result = new GoldskyPoolActivityResult("GOLDSKY", 145631520,
                Instant.parse("2026-12-24T20:00:00Z"), List.of(
                        swap("0xswap-1", "2026-12-24T19:10:00Z", "1")));

        PoolActivitySnapshot.Window window = GoldskyPoolActivityAdapter.adapt(QUERY, result,
                Instant.parse("2026-12-24T23:00:01Z"), Set.of(POOL));

        assertEquals(PoolActivityStatus.STALE, window.status());
        assertFalse(window.coverage().get(20));
    }

    @Test
    void rejectsUnknownPoolsDuplicateSwapsAndUncoveredBuckets() {
        GoldskyPoolActivityResult unknownPool = new GoldskyPoolActivityResult("GOLDSKY", 1,
                Instant.parse("2026-12-24T23:59:00Z"), List.of(
                        new GoldskyPoolActivityResult.Swap("0xswap-1", "0x" + "b".repeat(64), "V4",
                                Instant.parse("2026-12-24T00:10:00Z"), 1, "1")));
        assertThrows(IllegalArgumentException.class, () -> GoldskyPoolActivityAdapter.adapt(QUERY, unknownPool,
                Instant.parse("2026-12-25T00:00:00Z"), Set.of(POOL)));

        GoldskyPoolActivityResult duplicateSwap = new GoldskyPoolActivityResult("GOLDSKY", 1,
                Instant.parse("2026-12-24T23:59:00Z"), List.of(
                        swap("0xswap-1", "2026-12-24T00:10:00Z", "1"),
                        swap("0xswap-1", "2026-12-24T00:20:00Z", "1")));
        assertThrows(IllegalArgumentException.class, () -> GoldskyPoolActivityAdapter.adapt(QUERY, duplicateSwap,
                Instant.parse("2026-12-25T00:00:00Z"), Set.of(POOL)));

        GoldskyPoolActivityResult uncoveredBucket = new GoldskyPoolActivityResult("GOLDSKY", 1,
                Instant.parse("2026-12-24T01:00:00Z"), List.of(
                        swap("0xswap-1", "2026-12-24T01:10:00Z", "1")));
        assertThrows(IllegalArgumentException.class, () -> GoldskyPoolActivityAdapter.adapt(QUERY, uncoveredBucket,
                Instant.parse("2026-12-24T01:30:00Z"), Set.of(POOL)));
    }

    private static GoldskyPoolActivityResult.Swap swap(String id, String timestamp, String amount) {
        return new GoldskyPoolActivityResult.Swap(id, POOL, "V4", Instant.parse(timestamp), 145631520, amount);
    }
}
