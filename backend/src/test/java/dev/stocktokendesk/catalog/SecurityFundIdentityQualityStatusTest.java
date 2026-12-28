package dev.stocktokendesk.catalog;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

class SecurityFundIdentityQualityStatusTest {
    @Test
    void parsesPersistedQualityStatus() {
        assertEquals(SecurityFundIdentity.QualityStatus.VERIFIED,
                SecurityFundIdentity.QualityStatus.fromDatabase("VERIFIED"));
    }

    @Test
    void rejectsUnknownPersistedQualityStatus() {
        assertThrows(IllegalStateException.class,
                () -> SecurityFundIdentity.QualityStatus.fromDatabase("UNKNOWN"));
    }
}
