package dev.stocktokendesk.chain;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class EvmAddressFormatTest {
    @Test
    void recognizesZeroAddressIndependentOfHexCase() {
        assertTrue(EvmAddressFormat.isZeroAddress(EvmAddressFormat.ZERO_ADDRESS));
        assertTrue(EvmAddressFormat.isZeroAddress("0X0000000000000000000000000000000000000000"));
        assertFalse(EvmAddressFormat.isZeroAddress("0x0000000000000000000000000000000000000001"));
        assertFalse(EvmAddressFormat.isZeroAddress(null));
    }
}
