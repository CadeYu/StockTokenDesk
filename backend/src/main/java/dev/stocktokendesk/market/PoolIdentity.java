package dev.stocktokendesk.market;

import dev.stocktokendesk.chain.AbiHexFormat;
import dev.stocktokendesk.chain.EvmAddressFormat;
import java.util.regex.Pattern;

public final class PoolIdentity {
    private static final Pattern V3_POOL = Pattern.compile("0x[0-9a-f]{" + EvmAddressFormat.ADDRESS_HEX_LENGTH + "}");
    private static final Pattern V4_POOL = Pattern.compile(EvmAddressFormat.PREFIX + "[0-9a-f]{" + AbiHexFormat.WORD_HEX_LENGTH + "}");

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
