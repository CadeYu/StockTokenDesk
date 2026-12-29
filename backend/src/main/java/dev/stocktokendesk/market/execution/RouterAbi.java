package dev.stocktokendesk.market.execution;

import dev.stocktokendesk.chain.AbiHexFormat;
import java.math.BigInteger;

/** One word-aligned router argument, without a hex prefix. */
record RouterAbi(String encoded, boolean dynamic) {
    RouterAbi {
        if (encoded.length() % AbiHexFormat.WORD_HEX_LENGTH != 0) {
            throw new IllegalArgumentException("Unaligned ABI argument");
        }
    }

    static String tuple(RouterAbi... arguments) {
        int headBytes = 0;
        for (RouterAbi argument : arguments) {
            headBytes += argument.dynamic ? AbiHexFormat.WORD_BYTES : byteLength(argument.encoded);
        }
        StringBuilder head = new StringBuilder();
        StringBuilder tail = new StringBuilder();
        for (RouterAbi argument : arguments) {
            if (argument.dynamic) {
                head.append(AbiHexFormat.word(headBytes + byteLength(tail)));
                tail.append(argument.encoded);
            } else {
                head.append(argument.encoded);
            }
        }
        return head.append(tail).toString();
    }

    static RouterAbi fixed(String words) {
        return new RouterAbi(words, false);
    }

    static RouterAbi dynamicTuple(RouterAbi... arguments) {
        return new RouterAbi(tuple(arguments), true);
    }

    static RouterAbi byteArray(String... values) {
        RouterAbi[] elements = new RouterAbi[values.length];
        for (int index = 0; index < values.length; index++) {
            elements[index] = bytes(values[index]);
        }
        // Element offsets are relative to the tuple after the array length word.
        return new RouterAbi(AbiHexFormat.word(values.length) + tuple(elements), true);
    }

    static RouterAbi bytes(String hex) {
        int padding = Math.floorMod(-hex.length(), AbiHexFormat.WORD_HEX_LENGTH);
        return new RouterAbi(AbiHexFormat.word(byteLength(hex)) + hex + "0".repeat(padding), true);
    }

    private static int byteLength(CharSequence hex) {
        if (hex.length() % AbiHexFormat.BYTE_HEX_LENGTH != 0) {
            throw new IllegalArgumentException("Incomplete ABI byte");
        }
        return hex.length() / AbiHexFormat.BYTE_HEX_LENGTH;
    }

    static RouterAbi address(String hex) {
        return word(new BigInteger(hex.substring(AbiHexFormat.HEX_PREFIX_LENGTH), AbiHexFormat.HEX_RADIX));
    }

    static RouterAbi flag(boolean value) {
        return word(value ? BigInteger.ONE : BigInteger.ZERO);
    }

    static RouterAbi word(long value) {
        return word(BigInteger.valueOf(value));
    }

    static RouterAbi word(BigInteger value) {
        return fixed(AbiHexFormat.word(value));
    }
}
