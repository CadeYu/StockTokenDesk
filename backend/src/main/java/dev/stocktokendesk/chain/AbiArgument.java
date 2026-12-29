package dev.stocktokendesk.chain;

import java.math.BigInteger;

/** One word-aligned ABI argument, without a hex prefix. */
public final class AbiArgument {
    private final String encoded;
    private final boolean dynamic;

    private AbiArgument(String encoded, boolean dynamic) {
        if (encoded.length() % AbiHexFormat.WORD_HEX_LENGTH != 0) {
            throw new IllegalArgumentException(ChainFormatMessages.UNALIGNED_ABI_ARGUMENT);
        }
        this.encoded = encoded;
        this.dynamic = dynamic;
    }

    public static String tuple(AbiArgument... arguments) {
        int headBytes = 0;
        for (AbiArgument argument : arguments) {
            headBytes += argument.dynamic ? AbiHexFormat.WORD_BYTES : byteLength(argument.encoded);
        }
        StringBuilder head = new StringBuilder();
        StringBuilder tail = new StringBuilder();
        for (AbiArgument argument : arguments) {
            if (argument.dynamic) {
                head.append(AbiHexFormat.word(headBytes + byteLength(tail)));
                tail.append(argument.encoded);
            } else {
                head.append(argument.encoded);
            }
        }
        return head.append(tail).toString();
    }

    public static AbiArgument fixed(String words) {
        return new AbiArgument(words, false);
    }

    public static AbiArgument dynamicTuple(AbiArgument... arguments) {
        return new AbiArgument(tuple(arguments), true);
    }

    public static AbiArgument byteArray(String... values) {
        AbiArgument[] elements = new AbiArgument[values.length];
        for (int index = 0; index < values.length; index++) {
            elements[index] = bytes(values[index]);
        }
        // Element offsets are relative to the tuple after the array length word.
        return new AbiArgument(AbiHexFormat.word(values.length) + tuple(elements), true);
    }

    public static AbiArgument bytes(String hex) {
        int padding = Math.floorMod(-hex.length(), AbiHexFormat.WORD_HEX_LENGTH);
        return new AbiArgument(AbiHexFormat.word(byteLength(hex)) + hex + "0".repeat(padding), true);
    }

    private static int byteLength(CharSequence hex) {
        if (hex.length() % AbiHexFormat.BYTE_HEX_LENGTH != 0) {
            throw new IllegalArgumentException(ChainFormatMessages.INCOMPLETE_ABI_BYTE);
        }
        return hex.length() / AbiHexFormat.BYTE_HEX_LENGTH;
    }

    public static AbiArgument address(String hex) {
        return fixed(AbiHexFormat.addressWord(EvmAddressFormat.normalize(hex)));
    }

    public static AbiArgument flag(boolean value) {
        return word(value ? BigInteger.ONE : BigInteger.ZERO);
    }

    public static AbiArgument word(long value) {
        return word(BigInteger.valueOf(value));
    }

    public static AbiArgument word(BigInteger value) {
        if (value.signum() < 0 || value.bitLength() > AbiHexFormat.WORD_BYTES * Byte.SIZE) {
            throw new IllegalArgumentException(ChainFormatMessages.UNSIGNED_ABI_WORD_REQUIRED);
        }
        return fixed(AbiHexFormat.word(value));
    }
}
