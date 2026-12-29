package dev.stocktokendesk.catalog;

enum MatchCardinality {
    NONE,
    UNIQUE,
    MULTIPLE;

    private static final int EMPTY_MATCH_COUNT = 0;
    private static final int UNIQUE_MATCH_COUNT = 1;

    static MatchCardinality from(int count) {
        if (count == EMPTY_MATCH_COUNT) {
            return NONE;
        }
        return count == UNIQUE_MATCH_COUNT ? UNIQUE : MULTIPLE;
    }
}
