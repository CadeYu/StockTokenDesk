package dev.stocktokendesk.chain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.math.BigInteger;
import org.junit.jupiter.api.Test;

class AbiArgumentTest {
    @Test
    void accountsForMultiwordStaticArgumentsAndPaddedTails() {
        String key = "ab".repeat(64);
        String payload = "12".repeat(33);
        String expected = key + "%064x%064x%064x".formatted(128, 224, 33)
                + payload + "00".repeat(31) + "00".repeat(32);
        assertEquals(expected, AbiArgument.tuple(AbiArgument.fixed(key), AbiArgument.bytes(payload), AbiArgument.bytes("")));
        assertThrows(IllegalArgumentException.class, () -> AbiArgument.bytes("a"));
        assertThrows(IllegalArgumentException.class, () -> AbiArgument.fixed("ff"));
    }

    @Test
    void normalizesAddressesAndRejectsInvalidWordInputs() {
        assertEquals("0".repeat(24) + "ab".repeat(20),
                AbiArgument.tuple(AbiArgument.address("0x" + "Ab".repeat(20))));
        assertThrows(IllegalArgumentException.class, () -> AbiArgument.address("0x01"));
        BigInteger limit = BigInteger.ONE.shiftLeft(256);
        assertEquals("ff".repeat(32), AbiArgument.tuple(AbiArgument.word(limit.subtract(BigInteger.ONE))));
        assertThrows(IllegalArgumentException.class, () -> AbiArgument.word(limit));
        assertThrows(IllegalArgumentException.class, () -> AbiArgument.word(-1));
    }
}
