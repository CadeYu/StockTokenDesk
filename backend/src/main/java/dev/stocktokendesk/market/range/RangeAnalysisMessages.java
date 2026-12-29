package dev.stocktokendesk.market.range;

import java.time.Duration;

final class RangeAnalysisMessages {
    private static final String FROM_TIME_ORDER = "Expected fromTime <= toTime";
    private static final String MAX_TIME_WINDOW_PREFIX = "Maximum time window is ";
    private static final String MAX_TIME_WINDOW_SUFFIX = " days";
    private static final String TOO_MANY_ROWS = "Window has too many rows; narrow the block range";
    private static final String BLOCK_RANGE_PREFIX = "Expected 1 to ";
    private static final String BLOCK_RANGE_SUFFIX = " consecutive blocks";
    private static final String PRICE_ORDER = "Expected 0 < lower < upper";
    private static final String MISSING_PARAMETER_PREFIX = "Missing ";
    private static final String WHOLE_SECOND_PREFIX = "Expected whole-second ";
    private static final String ISO_TIME_PREFIX = "Expected ISO-8601 ";
    private static final String ISO_TIME_SUFFIX = " with offset";
    private static final String PRICE_FORMAT = "Expected a bounded unsigned decimal price";
    private static final String BLOCK_WINDOW_PREFIX = "Time window spans more than ";
    private static final String BLOCK_WINDOW_SUFFIX = " blocks";

    private RangeAnalysisMessages() {}

    static String fromTimeOrder() {
        return FROM_TIME_ORDER;
    }

    static String maximumTimeWindow(Duration window) {
        return MAX_TIME_WINDOW_PREFIX + window.toDays() + MAX_TIME_WINDOW_SUFFIX;
    }

    static String tooManyRows() {
        return TOO_MANY_ROWS;
    }

    static String blockRange(int maxBlocks) {
        return BLOCK_RANGE_PREFIX + maxBlocks + BLOCK_RANGE_SUFFIX;
    }

    static String priceOrder() {
        return PRICE_ORDER;
    }

    static String missingParameter(String parameter) {
        return MISSING_PARAMETER_PREFIX + parameter;
    }

    static String wholeSecondParameter(String parameter) {
        return WHOLE_SECOND_PREFIX + parameter;
    }

    static String isoTimeParameter(String parameter) {
        return ISO_TIME_PREFIX + parameter + ISO_TIME_SUFFIX;
    }

    static String priceFormat() {
        return PRICE_FORMAT;
    }

    static String blockWindow(int maxBlocks) {
        return BLOCK_WINDOW_PREFIX + maxBlocks + BLOCK_WINDOW_SUFFIX;
    }
}
