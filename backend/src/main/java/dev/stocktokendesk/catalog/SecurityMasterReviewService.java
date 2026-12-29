package dev.stocktokendesk.catalog;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import dev.stocktokendesk.catalog.SecurityMasterReview.ReviewStatus;
import dev.stocktokendesk.catalog.SecurityMasterReviewMapper.QueueRow;
import java.sql.SQLException;
import java.util.ArrayList;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

final class SecurityMasterReviewService {
    private static final String REVIEW_SOURCE = "SECURITY_MASTER_REVIEW";
    private static final String REVIEW_SOURCE_URL = "internal://security-master-review";
    private static final String ETF_SOURCE = SecDataSource.COMPANY_TICKERS_MF.key();
    private static final String FUND_AUDITOR = "codex:sec-fund-audit";
    private static final String EXACT_MATCH_REVIEWER = "system:sec-exact-match";
    private static final String EXACT_MATCH_REASON = "Approved from a unique exact ticker match in SEC company_tickers.json; "
            + "no exchange, sector, industry, or website inferred.";
    private static final int NO_ROWS_UPDATED = 0;
    private final SecurityMasterReviewMapper reviewMapper;
    private final SecurityMasterReviewReader reader;
    private final SecurityMasterMapper securityMasterMapper;
    private final CompanyProfileMapper companyProfileMapper;
    private final SecurityFundIdentityMapper fundIdentityMapper;
    private final TransactionTemplate transactions;
    private final Clock clock;
    private final ObjectMapper objectMapper;
    private final String adminToken;

    SecurityMasterReviewService(SecurityMasterReviewMapper reviewMapper, SecurityMasterMapper securityMasterMapper,
                                CompanyProfileMapper companyProfileMapper, SecurityFundIdentityMapper fundIdentityMapper,
                                TransactionTemplate transactions, Clock clock, ObjectMapper objectMapper,
                                String adminToken) {
        this.reviewMapper = reviewMapper;
        this.reader = new SecurityMasterReviewReader(reviewMapper, objectMapper);
        this.securityMasterMapper = securityMasterMapper;
        this.companyProfileMapper = companyProfileMapper;
        this.fundIdentityMapper = fundIdentityMapper;
        this.transactions = transactions;
        this.clock = clock;
        this.objectMapper = objectMapper;
        this.adminToken = adminToken == null ? "" : adminToken;
    }

    boolean isAuthorized(String token) {
        return !adminToken.isBlank() && token != null && adminToken.equals(token);
    }

    List<SecurityMasterReview> queue() throws SQLException {
        return reader.queue();
    }

    SecurityMasterReview find(int chainId, String address) throws SQLException {
        return reader.find(chainId, normalizeAddress(address));
    }

    SecurityMasterReviewBatchReport approveEtfFundIdentities(List<SecurityFundReviewEvidence> evidence)
            throws SQLException {
        Map<String, QueueRow> byTicker = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        for (QueueRow candidate : reader.candidates()) byTicker.putIfAbsent(candidate.ticker(), candidate);
        int approved = 0;
        for (SecurityFundReviewEvidence item : evidence) {
            QueueRow candidate = item.ticker() == null ? null : byTicker.get(item.ticker());
            if (!isEligibleEtfCandidate(candidate, item)) continue;
            String reason = "Approved after SEC mutual fund identity audit. Registrant " + item.registrantName()
                    + " (CIK " + item.registrantCik() + ") matches the persisted registrant, series ID "
                    + candidate.fundSeriesId() + ", class ID " + candidate.fundClassId()
                    + ". No exchange, holdings, index composition, or performance was inferred. Evidence: "
                    + String.join(", ", item.sourceUrls());
            ReviewRequest request = new ReviewRequest(ReviewStatus.APPROVED.name(),
                    SecurityType.ETF.name(), item.registrantCik(),
                    item.seriesName(), item.seriesName(), null, null, null, null,
                    List.of(ETF_SOURCE, SecDataSource.SUBMISSIONS.key()),
                    FUND_AUDITOR, reason, candidate.ticker());
            approve(candidate, request);
            approved++;
        }
        return new SecurityMasterReviewBatchReport(approved, approved, evidence.size() - approved);
    }

    private static boolean isEligibleEtfCandidate(QueueRow candidate, SecurityFundReviewEvidence evidence) {
        return candidate != null
                && candidate.reviewStatus() == ReviewStatus.PENDING
                && (candidate.securityType() == null || candidate.securityType() == SecurityType.ETF)
                && evidence.registrantCik().equals(candidate.fundRegistrantCik())
                && evidence.seriesName() != null && !evidence.seriesName().isBlank()
                && evidence.registrantName() != null && !evidence.registrantName().isBlank()
                && evidence.sourceUrls() != null && !evidence.sourceUrls().isEmpty();
    }

    SecurityMasterReviewBatchReport approveSecExactMatches() throws SQLException {
        List<QueueRow> candidates = reader.candidates();
        int approved = 0;
        for (QueueRow candidate : candidates) {
            if (candidate.candidateStatus() != CompanyProfileCandidate.CandidateStatus.VERIFIED
                    || candidate.cik() != null || candidate.candidateCik() == null
                    || candidate.candidateLegalName() == null) continue;
            List<String> sources = reader.parseSourceSet(candidate.sourceSetJson());
            if (sources.isEmpty() || !SecDataSource.COMPANY_TICKERS.key().equals(sources.getFirst())) continue;
            ReviewRequest request = new ReviewRequest(ReviewStatus.APPROVED.name(), null, candidate.candidateCik(),
                    candidate.candidateLegalName(), candidate.candidateLegalName(), null, null, null, null,
                    List.of(SecDataSource.COMPANY_TICKERS.key()), EXACT_MATCH_REVIEWER, EXACT_MATCH_REASON, candidate.ticker());
            approve(candidate, request);
            approved++;
        }
        return new SecurityMasterReviewBatchReport(approved, approved, candidates.size() - approved);
    }

    private void approve(QueueRow candidate, ReviewRequest request) throws SQLException {
        String address = normalizeAddress(candidate.contractAddress());
        ReviewStatus next = validate(request);
        try {
            transactions.executeWithoutResult(status -> applyReview(candidate.chainId(), address, request, next));
        } catch (DataAccessException failure) {
            throw new SQLException(SecurityMasterReviewMessages.REVIEW_FAILURE, failure);
        }
    }

    SecurityMasterReview review(int chainId, String address, ReviewRequest request) throws SQLException {
        String normalizedAddress = normalizeAddress(address);
        ReviewStatus next = validate(request);
        try {
            return transactions.execute(status -> {
                applyReview(chainId, normalizedAddress, request, next);
                return reader.toReview(Objects.requireNonNull(reviewMapper.find(chainId, normalizedAddress)));
            });
        } catch (DataAccessException failure) {
            throw new SQLException(SecurityMasterReviewMessages.REVIEW_FAILURE, failure);
        }
    }

    private void applyReview(int chainId, String normalizedAddress, ReviewRequest request, ReviewStatus next) {
        QueueRow current = reviewMapper.find(chainId, normalizedAddress);
        if (current == null) {
            throw CatalogReviewFailures.securityMasterCandidateNotFound();
        }
        ReviewStatus previous = current.reviewStatus();
        if (!previous.canTransitionTo(next)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    SecurityMasterReviewMessages.invalidTransition(previous, next));
        }
        boolean approveEtf = next == ReviewStatus.APPROVED && SecurityType.parse(request.securityType()) == SecurityType.ETF;
        boolean retireEtf = next == ReviewStatus.RETIRED && current.securityType() == SecurityType.ETF;
        SecurityFundIdentityMapper.Row fundIdentity = approveEtf || retireEtf
                ? fundIdentityMapper.findIdentity(chainId, normalizedAddress) : null;
        if (approveEtf) validateFundPublication(request, fundIdentity);
        Instant now = clock.instant();
        String sourceSetJson = sourceSetJson(request.sourceSet());
        SecurityMasterReviewMapper.ReviewWrite write = new SecurityMasterReviewMapper.ReviewWrite(
                current.chainId(), current.contractAddress(), current.ticker(), current.tokenName(),
                current.candidateStatus().name(), current.candidateCik(), current.candidateLegalName(),
                request.securityType(), request.cik(), request.legalName(), request.displayName(),
                request.exchange(), request.sector(), request.industry(), request.website(), sourceSetJson,
                next.name(), request.reviewer().trim(), request.reason().trim(), Timestamp.from(now));
        reviewMapper.upsertCurrent(write);
        reviewMapper.insertEvent(current.chainId(), current.contractAddress(),
                previous.name(), write.reviewStatus(), write.reviewer(), write.reason(), write.reviewedAt());
        if (next == ReviewStatus.APPROVED) {
            publishApproved(current, request, now);
            if (approveEtf) updateFundQualityStatus(current, fundIdentity, SecurityFundIdentity.QualityStatus.VERIFIED);
        } else if (next == ReviewStatus.RETIRED) {
            retirePublished(securityMasterMapper.find(chainId, normalizedAddress), now);
            if (retireEtf) updateFundQualityStatus(current, fundIdentity, SecurityFundIdentity.QualityStatus.REVIEW_REQUIRED);
        }
    }

    private void publishApproved(QueueRow current, ReviewRequest request, Instant now) {
        SecurityMaster security = new SecurityMaster(current.chainId(), current.contractAddress(), request.cik(),
                request.legalName(), REVIEW_SOURCE, REVIEW_SOURCE_URL, now, SecurityMaster.QualityStatus.VERIFIED);
        securityMasterMapper.upsert(security);
        CompanyProfileObservation profile = new CompanyProfileObservation(current.chainId(), current.contractAddress(),
                request.displayName(), request.legalName(), current.ticker(), request.exchange(), request.sector(),
                request.industry(), request.website(), REVIEW_SOURCE, REVIEW_SOURCE_URL, now,
                CompanyProfileObservation.QualityStatus.VERIFIED);
        companyProfileMapper.upsert(profile);
    }

    private void retirePublished(SecurityMasterMapper.Row currentSecurity, Instant now) {
        if (currentSecurity == null) {
            return;
        }
        SecurityMaster security = new SecurityMaster(currentSecurity.chainId(), currentSecurity.contractAddress(),
                currentSecurity.cik(), currentSecurity.legalName(), REVIEW_SOURCE, REVIEW_SOURCE_URL, now,
                SecurityMaster.QualityStatus.REVIEW_REQUIRED);
        securityMasterMapper.upsert(security);
        CompanyProfileObservation profile = new CompanyProfileObservation(currentSecurity.chainId(),
                currentSecurity.contractAddress(), null, currentSecurity.legalName(), currentSecurity.legalName(), null, null, null,
                null, REVIEW_SOURCE, REVIEW_SOURCE_URL, now, CompanyProfileObservation.QualityStatus.UNAVAILABLE);
        companyProfileMapper.upsert(profile);
    }

    private String sourceSetJson(List<String> sourceSet) {
        try {
            List<String> values = new ArrayList<>();
            if (sourceSet != null) for (String source : sourceSet) {
                if (source == null) continue;
                String value = source.trim();
                if (!value.isEmpty() && !values.contains(value)) values.add(value);
            }
            return objectMapper.writeValueAsString(values);
        } catch (JsonProcessingException failure) {
            throw new IllegalArgumentException(SecurityMasterReviewMessages.SOURCE_SET_SERIALIZATION_FAILED, failure);
        }
    }

    private static String normalizeAddress(String address) {
        if (!CatalogIdentity.isTokenAddress(address)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, SecurityMasterReviewMessages.INVALID_CONTRACT_ADDRESS);
        }
        return address.toLowerCase(Locale.ROOT);
    }

    private static void validateFundPublication(ReviewRequest request, SecurityFundIdentityMapper.Row fundIdentity) {
        if (fundIdentity == null || !ETF_SOURCE.equals(fundIdentity.sourceName())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    SecurityMasterReviewMessages.ETF_IDENTITY_REQUIRED);
        }
        if (request.displayName() == null || request.displayName().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    SecurityMasterReviewMessages.ETF_DISPLAY_NAME_REQUIRED);
        }
        if (!fundIdentity.registrantCik().equals(request.cik())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    SecurityMasterReviewMessages.ETF_CIK_MISMATCH);
        }
        if (!containsSource(request.sourceSet(), ETF_SOURCE)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    SecurityMasterReviewMessages.ETF_SOURCE_REQUIRED);
        }
        if (fundIdentity.qualityStatus() == SecurityFundIdentity.QualityStatus.UNAVAILABLE) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    SecurityMasterReviewMessages.ETF_IDENTITY_UNAVAILABLE);
        }
    }

    private void updateFundQualityStatus(QueueRow current,
                                         SecurityFundIdentityMapper.Row fundIdentity,
                                         SecurityFundIdentity.QualityStatus qualityStatus) {
        if (fundIdentity == null) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    SecurityMasterReviewMessages.ETF_IDENTITY_REQUIRED_FOR_REVIEW);
        }
        int updated = fundIdentityMapper.setQualityStatus(current.chainId(), current.contractAddress(),
                qualityStatus.name());
        if (updated == NO_ROWS_UPDATED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    SecurityMasterReviewMessages.ETF_IDENTITY_UPDATE_FAILED);
        }
    }

    private static boolean containsSource(List<String> sourceSet, String source) {
        if (sourceSet == null) {
            return false;
        }
        for (String value : sourceSet) {
            if (value != null && source.equals(value.trim())) {
                return true;
            }
        }
        return false;
    }

    private static ReviewStatus validate(ReviewRequest request) {
        if (request == null || request.targetStatus() == null || request.reviewer() == null || request.reviewer().isBlank()
                || request.reason() == null || request.reason().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, SecurityMasterReviewMessages.REVIEW_REQUEST_REQUIRED);
        }
        if (request.securityType() != null && !SecurityType.isSupported(request.securityType())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, SecurityMasterReviewMessages.UNKNOWN_SECURITY_TYPE);
        }
        ReviewStatus target;
        try {
            target = ReviewStatus.parse(request.targetStatus());
        } catch (IllegalStateException failure) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, SecurityMasterReviewMessages.UNKNOWN_REVIEW_STATUS);
        }
        if (target == ReviewStatus.APPROVED) {
            if (!SecIdentifierFormat.isCik(request.cik()) || request.legalName() == null
                    || request.legalName().isBlank() || request.sourceSet() == null || request.sourceSet().isEmpty()) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        SecurityMasterReviewMessages.APPROVED_PUBLICATION_REQUIREMENTS);
            }
        }
        return target;
    }

    record ReviewRequest(String targetStatus, String securityType, String cik, String legalName, String displayName,
                         String exchange, String sector, String industry, String website, List<String> sourceSet,
                         String reviewer, String reason, String ticker) {
    }
}
