package dev.stocktokendesk.market.rpc;

import java.util.regex.Pattern;

public final class MarketRpcFormats {
    public static final Pattern HEX_PAYLOAD = Pattern.compile("0x[0-9a-fA-F]*");
    public static final Pattern HEX_VALUE = Pattern.compile("0x[0-9a-fA-F]+");
    public static final Pattern TOPIC = Pattern.compile("0x[0-9a-fA-F]{64}");
    public static final Pattern HASH = Pattern.compile("0x[0-9a-fA-F]{64}");
    public static final Pattern INDEXED_ADDRESS_TOPIC = Pattern.compile("0x0{24}[a-fA-F0-9]{40}");

    public static boolean isHexValue(String value, int expectedLength) {
        return value != null && value.length() == expectedLength && HEX_VALUE.matcher(value).matches();
    }

    private MarketRpcFormats() {
    }
}
