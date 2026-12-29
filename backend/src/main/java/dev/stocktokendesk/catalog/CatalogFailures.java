package dev.stocktokendesk.catalog;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

public final class CatalogFailures {
    private static final String SNAPSHOT_UNAVAILABLE = "Catalog snapshot unavailable";
    private static final String UNKNOWN_TOKEN = "Unknown token";

    private CatalogFailures() {
    }

    public static ResponseStatusException snapshotUnavailable() {
        return new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, SNAPSHOT_UNAVAILABLE);
    }

    public static ResponseStatusException unknownToken() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, UNKNOWN_TOKEN);
    }
}
