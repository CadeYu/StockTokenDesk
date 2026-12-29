package dev.stocktokendesk.market.activity;

import java.util.regex.Pattern;

final class PoolActivityFormats {
    static final int MAX_RAW_AMOUNT_DIGITS = 100;
    static final String ZERO_RAW_AMOUNT = "0";
    static final int ZERO_SWAP_COUNT = 0;
    static final int SWAP_COUNT_INCREMENT = 1;
    static final int NEXT_BUCKET_OFFSET = 1;
    static final Pattern RAW_AMOUNT = Pattern.compile(ZERO_RAW_AMOUNT + "|[1-9][0-9]{0,"
            + (MAX_RAW_AMOUNT_DIGITS - 1) + "}");

    private PoolActivityFormats() {
    }
}
