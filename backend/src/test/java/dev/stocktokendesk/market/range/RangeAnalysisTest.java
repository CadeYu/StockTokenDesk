package dev.stocktokendesk.market.range;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import static dev.stocktokendesk.market.range.RangeAnalysisMapper.Row;
import static org.junit.jupiter.api.Assertions.*;

class RangeAnalysisTest {
    static final String RBLX = "0x2ef5945cd5664876b6481fdacfaa2942995a4da8";
    static final String TTWO = "0xd9ab4b7fae6dc2f7020134ec744a8f53ef3e5e24";

    @Test void classifiesBothBoundsAndKeepsUnpriceableLegs() {
        RangeAnalysisService service = new RangeAnalysisService((p, f, t, l) -> List.of(
                row("1000000", "-1000000000000000000"), row("-2000000", "1000000000000000000"),
                row("2000001", "-1000000000000000000"), row("0", "1"), row("-1", "-1")), null);
        RangeAnalysisService.Report report = service.analyze(4663, RBLX, 1, 1, "1", "2");
        assertEquals(2, report.insideCount());
        assertEquals(1, report.outsideCount());
        assertEquals(2, report.unclassifiedCount());
        assertEquals("2", report.swaps().get(1).executionPrice());
        for (RangeAnalysisService.Swap swap : report.swaps().subList(3, 5)) {
            assertNull(swap.executionPrice());
            assertNull(swap.inRange());
        }
    }

    @Test void classifiesBeforeRoundingAndPreservesSignedRawLegs() {
        String settlement = "100000000000000000000000000000000000001";
        String stock = "-1" + "0".repeat(50);
        RangeAnalysisService service = new RangeAnalysisService((p, f, t, l) -> List.of(row(stock, settlement)), null);
        RangeAnalysisService.Swap swap = service.analyze(4663, TTWO, 1, 1, "0.9", "1").swaps().getFirst();
        assertEquals("1", swap.executionPrice());
        assertEquals(false, swap.inRange());
        assertEquals(stock, swap.stockAmountRaw());
        assertEquals(settlement, swap.settlementAmountRaw());
    }

    @Test void rejectsInvalidAndUnsupportedRequestsBeforeReading() {
        RangeAnalysisService service = new RangeAnalysisService((p, f, t, l) -> { throw new AssertionError("Unexpected read"); }, null);
        for (String price : List.of("-1", "0", "1e100", "1".repeat(79), "2", "3")) {
            assertEquals(HttpStatus.BAD_REQUEST, assertThrows(ResponseStatusException.class,
                    () -> service.analyze(4663, RBLX, 1, 1, price, "2")).getStatusCode());
        }
        for (long[] window : List.of(new long[]{-1, 0}, new long[]{2, 1}, new long[]{0, 10000})) {
            assertThrows(ResponseStatusException.class, () -> service.analyze(4663, RBLX, window[0], window[1], "1", "2"));
        }
        assertEquals(HttpStatus.NOT_FOUND, assertThrows(ResponseStatusException.class,
                () -> service.analyze(1, RBLX, 1, 1, "1", "2")).getStatusCode());
    }

    private static Row row(String a, String b) { return new Row(false, 1L, "tx", 0, a, b); }
}
