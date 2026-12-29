package dev.stocktokendesk.catalog;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.Test;

class SecTickerFormatTest {
    @Test
    void trimsAndUppercasesTickerValues() {
        assertEquals("AAPL", SecTickerFormat.normalize("  aapl  "));
    }

    @Test
    void rejectsMissingTickerValues() {
        assertNull(SecTickerFormat.normalize(null));
        assertNull(SecTickerFormat.normalize("  "));
    }
}
