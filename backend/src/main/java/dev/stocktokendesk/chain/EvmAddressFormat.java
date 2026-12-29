package dev.stocktokendesk.chain;

import java.util.Locale;
import java.util.regex.Pattern;

public final class EvmAddressFormat {
    public static final String PREFIX = "0x";
    public static final int ADDRESS_HEX_LENGTH = 40;
    public static final String ZERO_ADDRESS = PREFIX + "0".repeat(ADDRESS_HEX_LENGTH);
    private static final Pattern ADDRESS = Pattern.compile(PREFIX + "[0-9a-fA-F]{" + ADDRESS_HEX_LENGTH + "}");
    private static final Pattern LOWERCASE_ADDRESS = Pattern.compile(PREFIX + "[0-9a-f]{" + ADDRESS_HEX_LENGTH + "}");
    private static final Pattern LOWERCASE_HEX = Pattern.compile("[0-9a-f]+");

    private EvmAddressFormat() {
    }

    public static boolean isAddress(String value) {
        return value != null && ADDRESS.matcher(value).matches();
    }

    public static boolean isZeroAddress(String value) {
        return value != null && ZERO_ADDRESS.equalsIgnoreCase(value);
    }

    public static boolean isLowercaseAddress(String value) {
        return value != null && LOWERCASE_ADDRESS.matcher(value).matches();
    }

    public static boolean isLowercaseHex(String value, int expectedLength) {
        return value != null && value.length() == expectedLength && LOWERCASE_HEX.matcher(value).matches();
    }

    public static String normalize(String value) {
        if (!isAddress(value)) {
            throw new IllegalArgumentException(ChainFormatMessages.INVALID_EVM_ADDRESS);
        }
        return value.toLowerCase(Locale.ROOT);
    }
}
