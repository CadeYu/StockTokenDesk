package dev.stocktokendesk.catalog;

import java.io.IOException;
import java.sql.SQLException;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import org.springframework.transaction.support.TransactionTemplate;

final class SecurityFundIdentitySyncService {
    private enum MatchCardinality {
        NONE,
        UNIQUE,
        MULTIPLE;

        private static final int EMPTY_MATCH_COUNT = 0;
        private static final int UNIQUE_MATCH_COUNT = 1;

        private static MatchCardinality from(int count) {
            if (count == EMPTY_MATCH_COUNT) {
                return NONE;
            }
            return count == UNIQUE_MATCH_COUNT ? UNIQUE : MULTIPLE;
        }
    }

    private static final String SOURCE_NAME = SecDataSource.COMPANY_TICKERS_MF.key();
    private static final String SOURCE_URL = SecHttpDefaults.MUTUAL_FUNDS_URL;
    private static final String MATCH_REASON = "Exact ticker match in SEC company_tickers_mf.json. Registrant CIK, series ID, and class ID are recorded; fund identity still requires manual security review.";
    private final CatalogService catalog;
    private final CompanyProfileCandidateMapper candidateMapper;
    private final SecurityFundIdentityMapper mapper;
    private final SecMutualFundReferenceClient referenceClient;
    private final TransactionTemplate transactions;
    private final Clock clock;

    SecurityFundIdentitySyncService(CatalogService catalog,
                                    CompanyProfileCandidateMapper candidateMapper,
                                    SecurityFundIdentityMapper mapper,
                                    SecMutualFundReferenceClient referenceClient,
                                    TransactionTemplate transactions,
                                    Clock clock) {
        this.catalog = catalog;
        this.candidateMapper = candidateMapper;
        this.mapper = mapper;
        this.referenceClient = referenceClient;
        this.transactions = transactions;
        this.clock = clock;
    }

    SecurityFundIdentitySyncReport sync() throws SQLException, IOException {
        Optional<RhjSnapshot> latest = catalog.latest();
        if (latest.isEmpty()) {
            return new SecurityFundIdentitySyncReport(0, 0, 0, 0);
        }
        Map<String, List<SecMutualFundReference>> references = index(referenceClient.fetch());
        Map<String, RhjSnapshot.Token> tokens = tokenIndex(latest.get().tokens());
        List<CompanyProfileCandidateMapper.Row> candidates = new ArrayList<>();
        for (CompanyProfileCandidateMapper.Row row : candidateMapper.findAll()) {
            if (row.candidateStatus() == CompanyProfileCandidate.CandidateStatus.REVIEW_REQUIRED) {
                candidates.add(row);
            }
        }
        candidates.sort(Comparator.comparing(CompanyProfileCandidateMapper.Row::ticker)
                .thenComparing(CompanyProfileCandidateMapper.Row::chainId)
                .thenComparing(CompanyProfileCandidateMapper.Row::contractAddress));
        Instant observedAt = clock.instant();
        List<SecurityFundIdentity> identities = new ArrayList<>();
        int ambiguous = 0;
        int skipped = 0;
        for (CompanyProfileCandidateMapper.Row candidate : candidates) {
            String tokenKey = tokenKey(candidate.chainId(), candidate.contractAddress());
            RhjSnapshot.Token token = tokens.get(tokenKey);
            if (token == null) {
                skipped++;
                continue;
            }
            String ticker = token.ticker().trim().toUpperCase(Locale.ROOT);
            List<SecMutualFundReference> matches = references.getOrDefault(ticker, List.of());
            switch (MatchCardinality.from(matches.size())) {
                case UNIQUE -> identities.add(identity(token, matches.getFirst(), observedAt));
                case MULTIPLE -> ambiguous++;
                case NONE -> skipped++;
            }
        }
        transactions.executeWithoutResult(status -> {
            mapper.deleteAll();
            identities.forEach(mapper::upsert);
        });
        return new SecurityFundIdentitySyncReport(candidates.size(), identities.size(), ambiguous, skipped);
    }

    private static Map<String, RhjSnapshot.Token> tokenIndex(List<RhjSnapshot.Token> values) {
        Map<String, RhjSnapshot.Token> index = new HashMap<>();
        for (RhjSnapshot.Token value : values) {
            index.put(tokenKey(value.chainId(), value.contractAddress()), value);
        }
        return index;
    }

    private static Map<String, List<SecMutualFundReference>> index(List<SecMutualFundReference> values) {
        Map<String, List<SecMutualFundReference>> index = new HashMap<>();
        for (SecMutualFundReference value : values) {
            String ticker = value.ticker().trim().toUpperCase(Locale.ROOT);
            index.computeIfAbsent(ticker, ignored -> new ArrayList<>()).add(value);
        }
        for (List<SecMutualFundReference> matches : index.values()) {
            matches.sort(Comparator.comparing(SecMutualFundReference::registrantCik)
                    .thenComparing(SecMutualFundReference::seriesId)
                    .thenComparing(SecMutualFundReference::classId));
        }
        return index;
    }

    private static SecurityFundIdentity identity(RhjSnapshot.Token token,
                                                 SecMutualFundReference reference,
                                                 Instant observedAt) {
        return new SecurityFundIdentity(token.chainId(), token.contractAddress(), token.ticker(),
                reference.registrantCik(), reference.seriesId(), reference.classId(), SOURCE_NAME,
                SOURCE_URL, observedAt, SecurityFundIdentity.QualityStatus.REVIEW_REQUIRED, MATCH_REASON);
    }

    private static String tokenKey(int chainId, String contractAddress) {
        return chainId + ":" + contractAddress.toLowerCase(Locale.ROOT);
    }
}
