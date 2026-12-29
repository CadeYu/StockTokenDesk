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

final class CompanyProfileCandidateSyncService {
    private static final String SOURCE_NAME = SecDataSource.COMPANY_TICKERS.key();
    private static final String SOURCE_URL = SecHttpDefaults.COMPANY_TICKERS_URL;
    private final CatalogService catalog;
    private final CompanyProfileCandidateMapper mapper;
    private final SecCompanyTickerReferenceClient referenceClient;
    private final Clock clock;

    CompanyProfileCandidateSyncService(CatalogService catalog,
                                       CompanyProfileCandidateMapper mapper,
                                       SecCompanyTickerReferenceClient referenceClient,
                                       Clock clock) {
        this.catalog = catalog;
        this.mapper = mapper;
        this.referenceClient = referenceClient;
        this.clock = clock;
    }

    CompanyProfileCandidateSyncReport sync() throws SQLException, IOException {
        Optional<RhjSnapshot> latest = catalog.latest();
        if (latest.isEmpty()) {
            return new CompanyProfileCandidateSyncReport(0, 0, 0, 0);
        }
        Map<String, List<SecCompanyTickerReference>> references = index(referenceClient.fetch());
        Instant observedAt = clock.instant();
        List<RhjSnapshot.Token> tokens = new ArrayList<>(latest.get().tokens());
        tokens.sort(Comparator.comparingInt(RhjSnapshot.Token::chainId)
                .thenComparing(RhjSnapshot.Token::contractAddress));
        int verified = 0;
        int reviewRequired = 0;
        int unavailable = 0;
        for (RhjSnapshot.Token token : tokens) {
            CompanyProfileCandidate candidate = candidate(token, references, observedAt);
            mapper.upsert(candidate);
            switch (candidate.candidateStatus()) {
                case VERIFIED -> verified++;
                case REVIEW_REQUIRED -> reviewRequired++;
                case UNAVAILABLE -> unavailable++;
            }
        }
        return new CompanyProfileCandidateSyncReport(tokens.size(), verified, reviewRequired, unavailable);
    }

    private static Map<String, List<SecCompanyTickerReference>> index(List<SecCompanyTickerReference> values) {
        Map<String, List<SecCompanyTickerReference>> index = new HashMap<>();
        for (SecCompanyTickerReference value : values) {
            String ticker = value.ticker().trim().toUpperCase(Locale.ROOT);
            index.computeIfAbsent(ticker, ignored -> new ArrayList<>()).add(value);
        }
        for (List<SecCompanyTickerReference> matches : index.values()) {
            matches.sort(Comparator.comparing(SecCompanyTickerReference::cik)
                    .thenComparing(SecCompanyTickerReference::legalName));
        }
        return index;
    }

    private static CompanyProfileCandidate candidate(RhjSnapshot.Token token,
                                                     Map<String, List<SecCompanyTickerReference>> references,
                                                     Instant observedAt) {
        String ticker = token.ticker().trim().toUpperCase(Locale.ROOT);
        List<SecCompanyTickerReference> matches = references.getOrDefault(ticker, List.of());
        return switch (MatchCardinality.from(matches.size())) {
            case UNIQUE -> verifiedCandidate(token, matches.getFirst(), observedAt);
            case MULTIPLE -> reviewRequiredCandidate(token, observedAt,
                    "Ticker matches multiple SEC company_tickers.json records and requires manual security mapping.");
            case NONE -> reviewRequiredCandidate(token, observedAt,
                    "Ticker is absent from SEC company_tickers.json and requires manual mapping; this may be an ETF-like asset.");
        };
    }

    private static CompanyProfileCandidate verifiedCandidate(RhjSnapshot.Token token,
                                                              SecCompanyTickerReference match,
                                                              Instant observedAt) {
        return new CompanyProfileCandidate(token.chainId(), token.contractAddress(), token.ticker(), token.tokenName(),
                CompanyProfileCandidate.CandidateStatus.VERIFIED, match.cik(), match.legalName(), SOURCE_NAME,
                SOURCE_URL, observedAt,
                "Exact ticker match in SEC company_tickers.json. Sector, industry, exchange, and website still need enrichment.");
    }

    private static CompanyProfileCandidate reviewRequiredCandidate(RhjSnapshot.Token token,
                                                                    Instant observedAt,
                                                                    String reason) {
        return new CompanyProfileCandidate(token.chainId(), token.contractAddress(), token.ticker(), token.tokenName(),
                CompanyProfileCandidate.CandidateStatus.REVIEW_REQUIRED, null, null, SOURCE_NAME, SOURCE_URL,
                observedAt, reason);
    }
}
