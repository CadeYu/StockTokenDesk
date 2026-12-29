package dev.stocktokendesk.chain;

import java.util.Locale;
import java.util.regex.Pattern;

public final class EvmAddressFormat {
    public static final String PREFIX = "0x";
    public static final int ADDRESS_HEX_LENGTH = 40;
    private static final Pattern ADDRESS = Pattern.compile(PREFIX + "[0-9a-fA-F]{" + ADDRESS_HEX_LENGTH + "}");

    private EvmAddressFormat() {
    }

    public static boolean isAddress(String value) {
        return value != null && ADDRESS.matcher(value).matches();
    }

    public static String normalize(String value) {
        if (!isAddress(value)) {
            throw new IllegalArgumentException("Invalid EVM address");
        }
        return value.toLowerCase(Locale.ROOT);
    }
}
