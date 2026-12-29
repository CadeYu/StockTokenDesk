package dev.stocktokendesk.chain;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.math.BigInteger;
import org.junit.jupiter.api.Test;

class AbiHexFormatTest {
    @Test
    void readsWordsByIndexFromAnUnprefixedAbiPayload() {
        String words = AbiHexFormat.word(BigInteger.ONE) + AbiHexFormat.word(BigInteger.valueOf(42L));

        assertEquals(AbiHexFormat.word(BigInteger.ONE), AbiHexFormat.wordAt(words, 0));
        assertEquals(AbiHexFormat.word(BigInteger.valueOf(42L)), AbiHexFormat.wordAt(words, 1));
    }
}
