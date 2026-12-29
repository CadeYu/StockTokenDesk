package dev.stocktokendesk.catalog;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.Test;

class SicSectorTest {
    @Test
    void mapsKnownSicDivisionsToLocalLabels() {
        assertEquals("Agriculture & forestry", SicSector.from("0100"));
        assertEquals("Manufacturing", SicSector.from("3825"));
        assertEquals("Services", SicSector.from("7372"));
    }

    @Test
    void leavesUnmappedAndMalformedSicValuesUnknown() {
        assertNull(SicSector.from("1900"));
        assertNull(SicSector.from("6800"));
        assertNull(SicSector.from("not-a-sic"));
        assertNull(SicSector.from(null));
    }
}
