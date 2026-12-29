package dev.stocktokendesk.catalog;

import dev.stocktokendesk.chain.TokenAddressFormat;

final class CatalogIdentity {
    private CatalogIdentity() {
    }

    static boolean isTokenAddress(String value) {
        return TokenAddressFormat.isAddress(value);
    }

    static String normalizeAddress(String value) {
        return TokenAddressFormat.normalize(value);
    }
}
