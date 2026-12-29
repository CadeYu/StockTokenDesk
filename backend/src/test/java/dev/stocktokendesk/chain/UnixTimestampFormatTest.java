package dev.stocktokendesk.chain;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class UnixTimestampFormatTest {
    @Test
    void acceptsEpochAndFutureUnixSeconds() {
        assertTrue(UnixTimestampFormat.isValid(UnixTimestampFormat.MIN_UNIX_TIMESTAMP));
        assertTrue(UnixTimestampFormat.isValid(1L));
    }

    @Test
    void rejectsNegativeUnixSeconds() {
        assertFalse(UnixTimestampFormat.isValid(-1L));
    }
}
