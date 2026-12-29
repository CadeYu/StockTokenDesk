package dev.stocktokendesk.market;

import dev.stocktokendesk.chain.AbiHexFormat;
import dev.stocktokendesk.chain.EvmAddressFormat;

public final class PoolIdentity {
    private static final int V4_POOL_HEX_LENGTH = AbiHexFormat.WORD_HEX_LENGTH;

    private PoolIdentity() {
    }

    public static boolean isV3PoolId(String value) {
        return EvmAddressFormat.isLowercaseAddress(value);
    }

    public static boolean isV4PoolId(String value) {
        return value != null && value.startsWith(EvmAddressFormat.PREFIX)
                && EvmAddressFormat.isLowercaseHex(value.substring(EvmAddressFormat.PREFIX.length()), V4_POOL_HEX_LENGTH);
    }

    public static boolean isPoolId(String value) {
        return isV3PoolId(value) || isV4PoolId(value);
    }
}
