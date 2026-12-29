package dev.stocktokendesk.chain;

import java.math.BigInteger;

public final class AbiHexFormat {
    public static final int HEX_PREFIX_LENGTH = 2;
    public static final int HEX_RADIX = 16;
    public static final int BYTE_HEX_LENGTH = 2;
    public static final int WORD_BYTES = 32;
    public static final int WORD_HEX_LENGTH = WORD_BYTES * BYTE_HEX_LENGTH;
    public static final int ADDRESS_PADDING_HEX_LENGTH = WORD_HEX_LENGTH - EvmAddressFormat.ADDRESS_HEX_LENGTH;

    private AbiHexFormat() {
    }

    public static String addressWord(String address) {
        return "0".repeat(ADDRESS_PADDING_HEX_LENGTH) + address.substring(HEX_PREFIX_LENGTH);
    }

    public static String word(int value) {
        return ("%0" + WORD_HEX_LENGTH + "x").formatted(value);
    }

    public static String word(BigInteger value) {
        return ("%0" + WORD_HEX_LENGTH + "x").formatted(value);
    }

    public static String zeroWord() {
        return word(BigInteger.ZERO);
    }

    public static String wordAt(String words, int index) {
        int start = index * WORD_HEX_LENGTH;
        return words.substring(start, start + WORD_HEX_LENGTH);
    }
}
