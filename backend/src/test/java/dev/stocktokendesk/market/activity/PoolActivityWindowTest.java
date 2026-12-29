package dev.stocktokendesk.market.activity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;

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
        IllegalArgumentException failure = assertThrows(IllegalArgumentException.class,
                () -> PoolActivityWindow.parse("30d"));
        assertEquals(PoolActivityValidationMessages.UNSUPPORTED_WINDOW_PREFIX + "30d", failure.getMessage());
    }

    @Test
    void usesTheConfiguredRecentWindowForIndexAndReadPaths() {
        assertEquals(PoolActivityWindow.DAY, PoolActivityWindow.RECENT_ACTIVITY);
        assertEquals(PoolActivityWindow.RECENT_ACTIVITY.duration(), PoolActivityWindow.DAY.duration());
    }

    @Test
    void matchesOnlyTheExactDomainDuration() {
        assertTrue(PoolActivityWindow.DAY.matches(Duration.ofDays(1)));
        assertFalse(PoolActivityWindow.DAY.matches(Duration.ofHours(23)));
        assertTrue(PoolActivityWindow.WEEK.matches(Duration.ofDays(7)));
    }
}
