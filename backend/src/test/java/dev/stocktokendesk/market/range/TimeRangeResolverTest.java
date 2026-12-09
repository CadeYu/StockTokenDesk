package dev.stocktokendesk.market.range;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import static org.junit.jupiter.api.Assertions.*;
import static dev.stocktokendesk.market.range.RangeAnalysisTest.RBLX;

class TimeRangeResolverTest {
    @Test void rejectsInvalidTimeBeforeReading() {
        RangeAnalysisService service = new RangeAnalysisService(null, null);
        String start = "2026-12-01T08:00:00+08:00";
        for (String end : java.util.List.of("2026-12-02T00:00", "2026-12-01T00:00:00.1Z",
                "2026-11-30T23:59:59Z", "2026-12-08T00:00:01Z")) {
            assertEquals(HttpStatus.BAD_REQUEST, assertThrows(ResponseStatusException.class,
                    () -> service.analyzeTime(4663, RBLX, start, end, "1", "2")).getStatusCode());
        }
    }
}
