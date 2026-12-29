package dev.stocktokendesk.market;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class PoolIdentityTest {
    @Test
    void recognizesV3AndV4PoolIdentities() {
        assertTrue(PoolIdentity.isV3PoolId("0x" + "a".repeat(40)));
        assertTrue(PoolIdentity.isV4PoolId("0x" + "b".repeat(64)));
        assertTrue(PoolIdentity.isPoolId("0x" + "a".repeat(40)));
        assertTrue(PoolIdentity.isPoolId("0x" + "b".repeat(64)));
    }

    @Test
    void rejectsMalformedPoolIdentities() {
        assertFalse(PoolIdentity.isPoolId(null));
        assertFalse(PoolIdentity.isPoolId("0x" + "a".repeat(39)));
        assertFalse(PoolIdentity.isPoolId("0x" + "a".repeat(65)));
        assertFalse(PoolIdentity.isPoolId("0x" + "A".repeat(40)));
    }
}
