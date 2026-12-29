package dev.stocktokendesk.catalog;

final class RhjSnapshotMessages {
    static final String EXPECTED_SNAPSHOT = "Expected a reconciliation snapshot";
    static final String UNSUPPORTED_SCHEMA = "Unsupported reconciliation schema";
    static final String UNEXPECTED_CHAIN = "Unexpected snapshot chain";
    static final String UNEXPECTED_TOKEN_CHAIN = "Unexpected token chain";
    static final String RECORD_COUNT_MISMATCH = "RHJ record count mismatch";
    static final String USAGE = "Usage: RhjSnapshot <reconciliation.json>";

    static String missingGroup(String group) {
        return "Missing group: " + group;
    }

    static String duplicateTokenAddress(String address) {
        return "Duplicate token address: " + address;
    }

    static String invalidField(String name) {
        return "Invalid " + name;
    }

    static String missingField(String name) {
        return "Missing " + name;
    }

    private RhjSnapshotMessages() {
    }
}
