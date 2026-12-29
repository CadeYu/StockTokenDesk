package dev.stocktokendesk;

import java.util.regex.Pattern;

public final class SqlStateFormat {
    public static final String UNKNOWN = "unknown";
    private static final Pattern FORMAT = Pattern.compile("[A-Z0-9]{5}");

    private SqlStateFormat() {
    }

    public static boolean isValid(String value) {
        return value != null && FORMAT.matcher(value).matches();
    }
}
