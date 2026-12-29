package dev.stocktokendesk.market.rpc;

import java.util.regex.Pattern;

public final class MarketRpcFormats {
    public static final Pattern HEX_PAYLOAD = Pattern.compile("0x[0-9a-fA-F]*");
    public static final Pattern HEX_VALUE = Pattern.compile("0x[0-9a-fA-F]+");
    public static final Pattern TOPIC = Pattern.compile("0x[0-9a-fA-F]{64}");

    private MarketRpcFormats() {
    }
}
