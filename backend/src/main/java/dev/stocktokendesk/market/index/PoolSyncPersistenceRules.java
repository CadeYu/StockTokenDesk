package dev.stocktokendesk.market.index;

final class PoolSyncPersistenceRules {
    static final int EXPECTED_SINGLE_ROW_UPDATE = 1;

    private PoolSyncPersistenceRules() {
    }

    static boolean isExpectedSingleRowUpdate(int affectedRows) {
        return affectedRows == EXPECTED_SINGLE_ROW_UPDATE;
    }
}
