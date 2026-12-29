package dev.stocktokendesk.catalog;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

final class CatalogFailures {
    private static final String SNAPSHOT_UNAVAILABLE = "Catalog snapshot unavailable";
    private static final String UNKNOWN_TOKEN = "Unknown token";

    private CatalogFailures() {
    }

    static ResponseStatusException snapshotUnavailable() {
        return new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, SNAPSHOT_UNAVAILABLE);
    }

    static ResponseStatusException unknownToken() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, UNKNOWN_TOKEN);
    }
}
