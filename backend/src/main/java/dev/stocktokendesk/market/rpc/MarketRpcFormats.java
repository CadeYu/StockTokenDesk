package dev.stocktokendesk.market.rpc;

import dev.stocktokendesk.chain.AbiHexFormat;
import dev.stocktokendesk.chain.EvmAddressFormat;
import java.util.regex.Pattern;

public final class MarketRpcFormats {
    public static final Pattern HEX_PAYLOAD = Pattern.compile(EvmAddressFormat.PREFIX + "[0-9a-fA-F]*");
    public static final Pattern HEX_VALUE = Pattern.compile(EvmAddressFormat.PREFIX + "[0-9a-fA-F]+");
    public static final Pattern TOPIC = Pattern.compile(EvmAddressFormat.PREFIX + "[0-9a-fA-F]{"
            + AbiHexFormat.WORD_HEX_LENGTH + "}");
    public static final Pattern HASH = Pattern.compile(EvmAddressFormat.PREFIX + "[0-9a-fA-F]{"
            + AbiHexFormat.WORD_HEX_LENGTH + "}");
    public static final Pattern INDEXED_ADDRESS_TOPIC = Pattern.compile(EvmAddressFormat.PREFIX + "0{"
            + AbiHexFormat.ADDRESS_PADDING_HEX_LENGTH + "}[a-fA-F0-9]{" + EvmAddressFormat.ADDRESS_HEX_LENGTH + "}");

    public static boolean isHexValue(String value, int expectedLength) {
        return value != null && value.length() == expectedLength && HEX_VALUE.matcher(value).matches();
    }

    private MarketRpcFormats() {
    }
}
