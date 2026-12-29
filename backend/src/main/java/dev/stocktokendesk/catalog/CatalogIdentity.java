package dev.stocktokendesk.catalog;

import dev.stocktokendesk.chain.EvmAddressFormat;

final class CatalogIdentity {
    private CatalogIdentity() {
    }

    static boolean isTokenAddress(String value) {
        return EvmAddressFormat.isAddress(value);
    }

    static String normalizeAddress(String value) {
        if (!isTokenAddress(value)) {
            throw new IllegalArgumentException("Invalid token address");
        }
        return EvmAddressFormat.normalize(value);
    }
}
