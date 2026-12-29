package dev.stocktokendesk.market.activity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

class PoolActivityWindowTest {
    @Test
    void exposesTheSupportedPublicWindowLabelsFromTheDomainDefinition() {
        assertEquals("24h or 7d", PoolActivityWindow.supportedLabels());
    }

    @Test
    void parsesOnlyTheDeclaredPublicWindowLabels() {
        assertEquals(PoolActivityWindow.DAY, PoolActivityWindow.parse(PoolActivityDefaults.DEFAULT_WINDOW_LABEL));
        assertEquals(PoolActivityWindow.WEEK, PoolActivityWindow.parse("7d"));
        assertThrows(IllegalArgumentException.class, () -> PoolActivityWindow.parse("30d"));
    }
}
