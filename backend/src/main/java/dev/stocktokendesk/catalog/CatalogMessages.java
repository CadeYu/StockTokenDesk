package dev.stocktokendesk.catalog;

final class CatalogMessages {
    static final String SEARCH_TEXT_TOO_LONG = "Search text too long";
    static final String STORAGE_OPERATION_FAILED = "Catalog storage operation failed";
    static final String EDITORIAL_SCENE_REGISTRY_READ_FAILED = "Cannot read editorial scene registry";

    static String hashAlgorithmUnavailable(String algorithm) {
        return algorithm + " is unavailable";
    }

    private CatalogMessages() {
    }
}
