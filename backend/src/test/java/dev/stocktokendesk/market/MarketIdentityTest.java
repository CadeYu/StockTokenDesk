package dev.stocktokendesk.market;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class MarketIdentityTest {
    private static final String LOWERCASE_ADDRESS = "0x1234567890abcdef1234567890abcdef12345678";
    private static final String MIXED_CASE_ADDRESS = "0x1234567890ABCDEF1234567890aBcDeF12345678";

    @Test
    void acceptsAValidTokenAddress() {
        assertTrue(MarketIdentity.isTokenAddress(LOWERCASE_ADDRESS));
    }

    @Test
    void rejectsNullAndMalformedTokenAddresses() {
        assertFalse(MarketIdentity.isTokenAddress(null));
        assertFalse(MarketIdentity.isTokenAddress("0x1234"));
        assertFalse(MarketIdentity.isTokenAddress("1234567890abcdef1234567890abcdef12345678"));
    }

    @Test
    void normalizesAValidTokenAddress() {
        assertEquals(LOWERCASE_ADDRESS, MarketIdentity.normalizeTokenAddress(MIXED_CASE_ADDRESS));
    }

    @Test
    void rejectsAnInvalidAddressDuringNormalization() {
        assertThrows(IllegalArgumentException.class, () -> MarketIdentity.normalizeTokenAddress("0x1234"));
    }
}
