package dev.stocktokendesk.market.activity;

import java.util.regex.Pattern;

final class PoolActivityFormats {
    static final Pattern RAW_AMOUNT = Pattern.compile("0|[1-9][0-9]{0,99}");

    private PoolActivityFormats() {
    }
}
