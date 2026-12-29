package dev.stocktokendesk.market;

import java.util.regex.Pattern;

public final class PoolIdentity {
    private static final Pattern V3_POOL = Pattern.compile("0x[0-9a-f]{40}");
    private static final Pattern V4_POOL = Pattern.compile("0x[0-9a-f]{64}");

    private PoolIdentity() {
    }

    public static boolean isV3PoolId(String value) {
        return value != null && V3_POOL.matcher(value).matches();
    }

    public static boolean isV4PoolId(String value) {
        return value != null && V4_POOL.matcher(value).matches();
    }

    public static boolean isPoolId(String value) {
        return isV3PoolId(value) || isV4PoolId(value);
    }
}
