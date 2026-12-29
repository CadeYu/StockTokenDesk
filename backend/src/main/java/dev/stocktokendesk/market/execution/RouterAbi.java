package dev.stocktokendesk.market.execution;

import dev.stocktokendesk.chain.AbiHexFormat;
import dev.stocktokendesk.chain.EvmQuantityFormat;
import java.math.BigInteger;

final class RouterAbi {
    private static final BigInteger ABI_FALSE = BigInteger.ZERO;
    private static final BigInteger ABI_TRUE = BigInteger.ONE;

    private RouterAbi() {
    }

    static String byteArray(String... values) {
        StringBuilder offsets = new StringBuilder();
        StringBuilder payload = new StringBuilder();
        for (String value : values) {
            offsets.append(word(values.length * (long) AbiHexFormat.WORD_BYTES
                    + payload.length() / AbiHexFormat.HEX_PREFIX_LENGTH));
            payload.append(bytes(value));
        }
        return word(values.length) + offsets + payload;
    }

    static String bytes(String hex) {
        int padding = (AbiHexFormat.WORD_HEX_LENGTH
                - hex.length() % AbiHexFormat.WORD_HEX_LENGTH) % AbiHexFormat.WORD_HEX_LENGTH;
        return word(hex.length() / AbiHexFormat.HEX_PREFIX_LENGTH) + hex + "0".repeat(padding);
    }

    static String address(String hex) {
        return word(new BigInteger(hex.substring(AbiHexFormat.HEX_PREFIX_LENGTH), AbiHexFormat.HEX_RADIX));
    }

    static String zeroWord() {
        return AbiHexFormat.word(BigInteger.ZERO);
    }

    static String booleanWord(boolean value) {
        return word(value ? ABI_TRUE : ABI_FALSE);
    }

    static String word(long value) {
        return word(BigInteger.valueOf(value));
    }

    static String word(BigInteger value) {
        return AbiHexFormat.word(value);
    }

    static String nativeValue() {
        return EvmQuantityFormat.ZERO_QUANTITY;
    }
}
