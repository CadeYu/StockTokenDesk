package dev.stocktokendesk.catalog;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class SecurityTypeTest {
    @Test
    void parsesSupportedTypesAtTheExternalStringBoundary() {
        assertEquals(SecurityType.EQUITY, SecurityType.parse("equity"));
        assertEquals(SecurityType.ETF, SecurityType.parse("ETF"));
        assertEquals(SecurityType.OTHER, SecurityType.parse("Other"));
        assertTrue(SecurityType.isSupported("equity"));
    }

    @Test
    void rejectsMissingAndUnknownTypes() {
        assertNull(SecurityType.parse(null));
        assertNull(SecurityType.parse(""));
        assertNull(SecurityType.parse("UNKNOWN"));
    }
}
