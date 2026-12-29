package dev.stocktokendesk.catalog;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class CatalogIdentityTest {
    private static final String ADDRESS = "0xAbCdEf0123456789AbCdEf0123456789AbCdEf01";

    @Test
    void validatesAndNormalizesTokenAddresses() {
        assertTrue(CatalogIdentity.isTokenAddress(ADDRESS));
        assertEquals(ADDRESS.toLowerCase(java.util.Locale.ROOT), CatalogIdentity.normalizeAddress(ADDRESS));
    }

    @Test
    void createsStableTokenKeysAcrossAddressCase() {
        assertEquals("4663:0xabcdef0123456789abcdef0123456789abcdef01",
                CatalogIdentity.tokenKey(4663, ADDRESS));
    }

    @Test
    void rejectsMalformedTokenAddresses() {
        assertFalse(CatalogIdentity.isTokenAddress(null));
        assertFalse(CatalogIdentity.isTokenAddress("0x1234"));
        assertThrows(IllegalArgumentException.class, () -> CatalogIdentity.normalizeAddress("0x1234"));
    }
}
