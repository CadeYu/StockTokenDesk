package dev.stocktokendesk.market.activity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

import dev.stocktokendesk.market.index.PoolProtocol;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class PoolActivityAdapterTest {
    private static final String TOKEN = "0x" + "1".repeat(40);
    private static final String POOL = "0x" + "a".repeat(64);
    private static final PoolActivityQuery QUERY = new PoolActivityQuery(4663, TOKEN, List.of(POOL),
            Instant.parse("2026-12-24T00:00:00Z"), Instant.parse("2026-12-25T00:00:00Z"), 3600);

    @Test
    void aggregatesStandardSwapEntitiesWithoutLosingRawAmounts() {
        PoolActivityResult result = new PoolActivityResult("RPC_INDEXER", 145631520,
                Instant.parse("2026-12-25T00:00:00Z"), List.of(
                        swap("0xswap-1", "2026-12-24T00:10:00Z", "9007199254740993"),
                        swap("0xswap-2", "2026-12-24T00:20:00Z", "7")));

        PoolActivitySnapshot.Window window = PoolActivityAdapter.adapt(QUERY, result,
                Instant.parse("2026-12-25T00:00:00Z"), Set.of(POOL));

        assertEquals("24h", window.window());
        assertEquals("RPC_INDEXER", window.source());
        assertEquals(PoolActivityFreshnessBasis.INDEXED_BLOCK.name(), window.freshnessBasis());
        assertEquals(PoolActivityStatus.AVAILABLE, window.status());
        assertEquals(POOL, window.pools().getFirst().poolId());
        assertEquals("9007199254741000", window.pools().getFirst().volumeRaw().getFirst());
        assertEquals(2, window.pools().getFirst().swapCount().getFirst());
        assertEquals(24, window.coverage().size());
        int covered = 0;
        for (Boolean value : window.coverage()) {
            if (value) covered++;
        }
        assertEquals(24, covered);
    }

    @Test
    void marksProviderDataStaleFromTheProviderIndexTime() {
        PoolActivityResult result = new PoolActivityResult("RPC_INDEXER", 145631520,
                Instant.parse("2026-12-24T20:00:00Z"), List.of(
                        swap("0xswap-1", "2026-12-24T19:10:00Z", "1")));

        PoolActivitySnapshot.Window window = PoolActivityAdapter.adapt(QUERY, result,
                Instant.parse("2026-12-24T23:00:01Z"), Set.of(POOL));

        assertEquals(PoolActivityStatus.STALE, window.status());
        assertFalse(window.coverage().get(20));
    }

    @Test
    void rejectsUnknownPoolsAndDuplicateSwapsButKeepsKnownPartialSwaps() {
        PoolActivityResult unknownPool = new PoolActivityResult("RPC_INDEXER", 1,
                Instant.parse("2026-12-24T23:59:00Z"), List.of(
                        new PoolActivityResult.Swap("0xswap-1", "0x" + "b".repeat(64), PoolProtocol.V4,
                                Instant.parse("2026-12-24T00:10:00Z"), 1, "1")));
        assertThrows(IllegalArgumentException.class, () -> PoolActivityAdapter.adapt(QUERY, unknownPool,
                Instant.parse("2026-12-25T00:00:00Z"), Set.of(POOL)));

        PoolActivityResult duplicateSwap = new PoolActivityResult("RPC_INDEXER", 1,
                Instant.parse("2026-12-24T23:59:00Z"), List.of(
                        swap("0xswap-1", "2026-12-24T00:10:00Z", "1"),
                        swap("0xswap-1", "2026-12-24T00:20:00Z", "1")));
        assertThrows(IllegalArgumentException.class, () -> PoolActivityAdapter.adapt(QUERY, duplicateSwap,
                Instant.parse("2026-12-25T00:00:00Z"), Set.of(POOL)));

        PoolActivityResult partialCoverage = new PoolActivityResult("RPC_INDEXER", 1,
                Instant.parse("2026-12-24T01:00:00Z"), List.of(
                        swap("0xswap-3", "2026-12-24T01:10:00Z", "1")));
        PoolActivitySnapshot.Window partial = PoolActivityAdapter.adapt(QUERY, partialCoverage,
                Instant.parse("2026-12-24T01:30:00Z"), Set.of(POOL));
        assertEquals(PoolActivityStatus.SYNCING, partial.status());
        assertEquals(1, partial.pools().getFirst().swapCount().get(1));
    }

    private static PoolActivityResult.Swap swap(String id, String timestamp, String amount) {
        return new PoolActivityResult.Swap(id, POOL, PoolProtocol.V4, Instant.parse(timestamp), 145631520, amount);
    }
}
