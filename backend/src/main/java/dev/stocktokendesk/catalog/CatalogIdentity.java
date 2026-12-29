package dev.stocktokendesk.catalog;

import dev.stocktokendesk.chain.TokenAddressFormat;
import java.util.Locale;

final class CatalogIdentity {
    private CatalogIdentity() {
    }

    static boolean isTokenAddress(String value) {
        return TokenAddressFormat.isAddress(value);
    }

    static String normalizeAddress(String value) {
        return TokenAddressFormat.normalize(value);
    }

    static String tokenKey(int chainId, String contractAddress) {
        return chainId + ":" + contractAddress.toLowerCase(Locale.ROOT);
    }
}
