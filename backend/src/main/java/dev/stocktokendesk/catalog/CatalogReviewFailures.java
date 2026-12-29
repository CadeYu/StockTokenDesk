package dev.stocktokendesk.catalog;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

final class CatalogReviewFailures {
    private static final String AUTHORIZATION_REQUIRED = "Asset review authorization required";
    private static final String SECURITY_MASTER_CANDIDATE_NOT_FOUND = "Security master candidate not found";

    private CatalogReviewFailures() {
    }

    static ResponseStatusException authorizationRequired() {
        return new ResponseStatusException(HttpStatus.FORBIDDEN, AUTHORIZATION_REQUIRED);
    }

    static ResponseStatusException securityMasterCandidateNotFound() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, SECURITY_MASTER_CANDIDATE_NOT_FOUND);
    }
}
