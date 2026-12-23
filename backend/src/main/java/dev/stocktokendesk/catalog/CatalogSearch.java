package dev.stocktokendesk.catalog;

import java.time.LocalDate;
import java.util.List;

public final class CatalogSearch {
    public enum Status { FOUND, NO_MATCH, NO_SNAPSHOT }
    public enum MappingStatus { VERIFIED, REVIEW_REQUIRED, UNAVAILABLE }

    public record Candidate(int chainId, String contractAddress, String rhjUid, String ticker,
                            String tokenName, MappingStatus mappingStatus) {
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
