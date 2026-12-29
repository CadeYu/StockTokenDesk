package dev.stocktokendesk.catalog;

import java.time.LocalDate;
import java.util.Locale;
import java.util.List;

public final class CatalogSearch {
    public enum Status { FOUND, NO_MATCH, NO_SNAPSHOT }
    public enum MappingStatus {
        VERIFIED,
        REVIEW_REQUIRED,
        UNAVAILABLE;

        static MappingStatus parse(String value) {
            if (value == null || value.isBlank()) {
                return REVIEW_REQUIRED;
            }
            try {
                return valueOf(value.toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException invalid) {
                return REVIEW_REQUIRED;
            }
        }
    }

    public record Candidate(int chainId, String contractAddress, String rhjUid, String ticker,
                            String tokenName, MappingStatus mappingStatus) {
        String normalizedAddress() {
            return contractAddress.toLowerCase(Locale.ROOT);
        }
    }

    public record Result(LocalDate observedDate, Status status, List<Candidate> candidates) {
        public Result {
            candidates = List.copyOf(candidates);
        }

        static Result noMatch(LocalDate observedDate) {
            return new Result(observedDate, Status.NO_MATCH, List.of());
        }
    }
}
