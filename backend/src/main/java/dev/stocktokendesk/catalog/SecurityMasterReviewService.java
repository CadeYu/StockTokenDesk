package dev.stocktokendesk.catalog;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

final class SecurityMasterReviewService {
    private static final String REVIEW_SOURCE = "SECURITY_MASTER_REVIEW";
    private static final String REVIEW_SOURCE_URL = "internal://security-master-review";
    private static final String ETF_SOURCE = SecDataSource.COMPANY_TICKERS_MF.key();
    private final SecurityMasterReviewMapper reviewMapper;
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
        try {
            List<SecurityMasterReview> reviews = new java.util.ArrayList<>();
            for (SecurityMasterReviewMapper.QueueRow row : reviewMapper.queue()) {
                reviews.add(toReview(row));
            }
            return reviews;
        } catch (DataAccessException failure) {
            throw new SQLException("Security master review queue failed", failure);
        }
    }

    SecurityMasterReview find(int chainId, String address) throws SQLException {
        String normalizedAddress = normalizeAddress(address);
        try {
            SecurityMasterReviewMapper.QueueRow row = reviewMapper.find(chainId, normalizedAddress);
            if (row == null) {
                throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Security master candidate not found");
            }
            return toReview(row);
        } catch (DataAccessException failure) {
            throw new SQLException("Security master review lookup failed", failure);
        }
    }

    SecurityMasterReviewBatchReport approveEtfFundIdentities(List<SecurityFundReviewEvidence> evidence)
            throws SQLException {
        int eligible = 0;
        int approved = 0;
        int skipped = 0;
        List<SecurityMasterReview> queue = queue();
        for (SecurityFundReviewEvidence item : evidence) {
            SecurityMasterReview candidate = null;
            for (SecurityMasterReview value : queue) {
                if (value.ticker().equalsIgnoreCase(item.ticker())) {
                    candidate = value;
                    break;
                }
            }
            if (!isEligibleEtfCandidate(candidate, item)) {
                skipped++;
                continue;
            }
            eligible++;
            String reason = "Approved after SEC mutual fund identity audit. Registrant " + item.registrantName()
                    + " (CIK " + item.registrantCik() + ") matches the persisted registrant, series ID "
                    + candidate.fundSeriesId() + ", class ID " + candidate.fundClassId()
                    + ". No exchange, holdings, index composition, or performance was inferred. Evidence: "
                    + String.join(", ", item.sourceUrls());
            ReviewRequest request = new ReviewRequest(SecurityMasterReview.ReviewStatus.APPROVED.name(),
                    SecurityType.ETF.name(), item.registrantCik(),
                    item.seriesName(), item.seriesName(), null, null, null, null,
                    List.of(SecDataSource.COMPANY_TICKERS_MF.key(), SecDataSource.SUBMISSIONS.key()),
                    "codex:sec-fund-audit", reason, candidate.ticker());
            review(candidate.chainId(), candidate.contractAddress(), request);
            approved++;
        }
        return new SecurityMasterReviewBatchReport(eligible, approved, skipped);
    }

    private static boolean isEligibleEtfCandidate(SecurityMasterReview candidate, SecurityFundReviewEvidence evidence) {
        return candidate != null
                && candidate.reviewStatus() == SecurityMasterReview.ReviewStatus.PENDING
                && (candidate.securityType() == null || SecurityType.parse(candidate.securityType()) == SecurityType.ETF)
                && evidence.ticker().equalsIgnoreCase(candidate.ticker())
                && evidence.registrantCik().equals(candidate.fundRegistrantCik())
                && evidence.seriesName() != null && !evidence.seriesName().isBlank()
                && evidence.registrantName() != null && !evidence.registrantName().isBlank()
                && evidence.sourceUrls() != null && !evidence.sourceUrls().isEmpty();
    }

    SecurityMasterReviewBatchReport approveSecExactMatches() throws SQLException {
        int eligible = 0;
        int approved = 0;
        int skipped = 0;
        for (SecurityMasterReview candidate : queue()) {
            if (candidate.candidateStatus() != CompanyProfileCandidate.CandidateStatus.VERIFIED
                    || candidate.cik() != null || candidate.candidateCik() == null
                    || candidate.candidateLegalName() == null || !SecDataSource.COMPANY_TICKERS.key().equals(candidate.sourceSet().getFirst())) {
                skipped++;
                continue;
            }
            eligible++;
            ReviewRequest request = new ReviewRequest(SecurityMasterReview.ReviewStatus.APPROVED.name(), null,
                    candidate.candidateCik(),
                    candidate.candidateLegalName(), candidate.candidateLegalName(), null, null, null, null,
                    List.of(SecDataSource.COMPANY_TICKERS.key()), "system:sec-exact-match",
                    "Approved from a unique exact ticker match in SEC company_tickers.json; no exchange, sector, industry, or website inferred.",
                    candidate.ticker());
            review(candidate.chainId(), candidate.contractAddress(), request);
            approved++;
        }
        return new SecurityMasterReviewBatchReport(eligible, approved, skipped);
    }

    SecurityMasterReview review(int chainId, String address, ReviewRequest request) throws SQLException {
        String normalizedAddress = normalizeAddress(address);
        validate(request);
        try {
            SecurityMasterReview result = transactions.execute(status -> {
                SecurityMasterReviewMapper.QueueRow current = reviewMapper.find(chainId, normalizedAddress);
                if (current == null) {
                    throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Security master candidate not found");
                }
                SecurityFundIdentityMapper.Row fundIdentity = fundIdentityMapper.findIdentity(chainId, normalizedAddress);
                SecurityMasterReview.ReviewStatus previous = current.reviewStatus();
                SecurityMasterReview.ReviewStatus next = parseStatus(request.targetStatus());
                if (!canTransition(previous, next)) {
                    throw new ResponseStatusException(HttpStatus.CONFLICT,
                            "Invalid security master review transition: " + previous + " -> " + next);
                }
                if (next == SecurityMasterReview.ReviewStatus.APPROVED) {
                    validateApprovedPublication(current, request, fundIdentity);
                }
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
                        previous.name(), next.name(), request.reviewer().trim(), request.reason().trim(), Timestamp.from(now));
                if (next == SecurityMasterReview.ReviewStatus.APPROVED) {
                    publishApproved(current, request, fundIdentity, now);
                } else if (next == SecurityMasterReview.ReviewStatus.RETIRED) {
                    retirePublished(current, request, now);
                }
                return toReview(Objects.requireNonNull(reviewMapper.find(chainId, normalizedAddress)));
            });
            return Objects.requireNonNull(result);
        } catch (DataAccessException failure) {
            throw new SQLException("Security master review failed", failure);
        }
    }

    static boolean canTransition(SecurityMasterReview.ReviewStatus previous, SecurityMasterReview.ReviewStatus next) {
        return switch (previous) {
            case PENDING -> next == SecurityMasterReview.ReviewStatus.APPROVED
                    || next == SecurityMasterReview.ReviewStatus.REJECTED;
            case REJECTED, RETIRED -> next == SecurityMasterReview.ReviewStatus.PENDING;
            case APPROVED -> next == SecurityMasterReview.ReviewStatus.RETIRED;
        };
    }

    private void publishApproved(SecurityMasterReviewMapper.QueueRow current, ReviewRequest request,
                                 SecurityFundIdentityMapper.Row fundIdentity, Instant now) {
        SecurityMaster security = new SecurityMaster(current.chainId(), current.contractAddress(), request.cik(),
                request.legalName(), REVIEW_SOURCE, REVIEW_SOURCE_URL, now, SecurityMaster.QualityStatus.VERIFIED);
        securityMasterMapper.upsert(security);
        CompanyProfileObservation profile = new CompanyProfileObservation(current.chainId(), current.contractAddress(),
                request.displayName(), request.legalName(), current.ticker(), request.exchange(), request.sector(),
                request.industry(), request.website(), REVIEW_SOURCE, REVIEW_SOURCE_URL, now,
                CompanyProfileObservation.QualityStatus.VERIFIED);
        companyProfileMapper.upsert(profile);
        if (isEtf(SecurityType.parse(request.securityType()))) {
            updateFundQualityStatus(current, fundIdentity, SecurityFundIdentity.QualityStatus.VERIFIED);
        }
    }

    private void retirePublished(SecurityMasterMapper.Row currentSecurity, ReviewRequest request, Instant now) {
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

    private void retirePublished(SecurityMasterReviewMapper.QueueRow current, ReviewRequest request, Instant now) {
        retirePublished(securityMasterMapper.find(current.chainId(), current.contractAddress()), request, now);
        if (isEtf(current.securityType())) {
            SecurityFundIdentityMapper.Row fundIdentity = fundIdentityMapper.findIdentity(current.chainId(), current.contractAddress());
            updateFundQualityStatus(current, fundIdentity, SecurityFundIdentity.QualityStatus.REVIEW_REQUIRED);
        }
    }

    private SecurityMasterReview toReview(SecurityMasterReviewMapper.QueueRow row) {
        List<SecurityMasterReview.Event> events = new java.util.ArrayList<>();
        for (SecurityMasterReviewMapper.EventRow event : reviewMapper.events(row.chainId(), row.contractAddress())) {
            events.add(toEvent(event));
        }
        return new SecurityMasterReview(row.chainId(), row.contractAddress(), row.ticker(), row.tokenName(),
                row.candidateStatus(), row.candidateCik(),
                row.candidateLegalName(), row.fundRegistrantCik(), row.fundSeriesId(), row.fundClassId(),
                name(row.fundQualityStatus()), name(row.securityType()), row.cik(), row.legalName(), row.displayName(),
                row.exchange(), row.sector(), row.industry(), row.website(), parseSourceSet(row.sourceSetJson()),
                row.reviewStatus(), row.reviewer(), row.reason(), instant(row.reviewedAt()), instant(row.updatedAt()),
                events);
    }

    private SecurityMasterReview.Event toEvent(SecurityMasterReviewMapper.EventRow row) {
        return new SecurityMasterReview.Event(row.eventId(), row.previousStatus().name(), row.nextStatus(),
                row.reviewer(), row.reason(), instant(row.occurredAt()));
    }

    private List<String> parseSourceSet(String value) {
        try {
            return objectMapper.readValue(value, objectMapper.getTypeFactory().constructCollectionType(List.class, String.class));
        } catch (JsonProcessingException failure) {
            throw new IllegalStateException("Invalid security review source set", failure);
        }
    }

    private String sourceSetJson(List<String> sourceSet) {
        try {
            List<String> values = new java.util.ArrayList<>();
            if (sourceSet != null) {
                java.util.Set<String> seen = new java.util.HashSet<>();
                for (String source : sourceSet) {
                    if (source == null) {
                        continue;
                    }
                    String value = source.trim();
                    if (!value.isEmpty() && seen.add(value)) {
                        values.add(value);
                    }
                }
            }
            return objectMapper.writeValueAsString(values);
        } catch (JsonProcessingException failure) {
            throw new IllegalArgumentException("Security review source set cannot be serialized", failure);
        }
    }

    private static SecurityMasterReview.ReviewStatus parseStatus(String value) {
        try {
            return SecurityMasterReview.ReviewStatus.valueOf(value.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException | NullPointerException failure) {
            throw new IllegalStateException("Unknown security master review status", failure);
        }
    }

    private static Instant instant(Timestamp value) {
        return value == null ? null : value.toInstant();
    }

    private static String normalizeAddress(String address) {
        if (address == null || !address.matches("0x[0-9a-fA-F]{40}")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid contract address");
        }
        return address.toLowerCase(Locale.ROOT);
    }

    private static void validateApprovedPublication(SecurityMasterReviewMapper.QueueRow current,
                                                    ReviewRequest request,
                                                    SecurityFundIdentityMapper.Row fundIdentity) {
        if (!isEtf(SecurityType.parse(request.securityType()))) {
            return;
        }
        if (fundIdentity == null || !ETF_SOURCE.equals(fundIdentity.sourceName())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "ETF approval requires SEC mutual fund identity evidence");
        }
        if (request.displayName() == null || request.displayName().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "ETF approval requires a display name");
        }
        if (!fundIdentity.registrantCik().equals(request.cik())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "ETF approval CIK must match the SEC mutual fund registrant CIK");
        }
        if (!containsSource(request.sourceSet(), ETF_SOURCE)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "ETF approval requires SEC mutual fund evidence in sourceSet");
        }
        if (SecurityFundIdentity.QualityStatus.fromDatabase(fundIdentity.qualityStatus())
                == SecurityFundIdentity.QualityStatus.UNAVAILABLE) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "ETF approval cannot use unavailable fund identity evidence");
        }
    }

    private void updateFundQualityStatus(SecurityMasterReviewMapper.QueueRow current,
                                         SecurityFundIdentityMapper.Row fundIdentity,
                                         SecurityFundIdentity.QualityStatus qualityStatus) {
        if (fundIdentity == null) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "ETF review requires a persisted fund identity");
        }
        int updated = fundIdentityMapper.setQualityStatus(current.chainId(), current.contractAddress(),
                qualityStatus.name());
        if (updated == 0) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "ETF fund identity could not be updated");
        }
    }

    private static boolean isEtf(SecurityType securityType) {
        return securityType == SecurityType.ETF;
    }

    private static String name(Enum<?> value) {
        return value == null ? null : value.name();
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

    private static void validate(ReviewRequest request) {
        if (request == null || request.targetStatus() == null || request.reviewer() == null || request.reviewer().isBlank()
                || request.reason() == null || request.reason().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Target status, reviewer, and reason are required");
        }
        if (request.securityType() != null && !SecurityType.isSupported(request.securityType())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unknown security type");
        }
        SecurityMasterReview.ReviewStatus target;
        try {
            target = parseStatus(request.targetStatus());
        } catch (IllegalStateException failure) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unknown security review status");
        }
        if (target == SecurityMasterReview.ReviewStatus.APPROVED) {
            if (request.cik() == null || !request.cik().matches("[0-9]{10}") || request.legalName() == null
                    || request.legalName().isBlank() || request.sourceSet() == null || request.sourceSet().isEmpty()) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "Approved publication requires a ten-digit CIK, legal name, and source set");
            }
        }
    }

    record ReviewRequest(String targetStatus, String securityType, String cik, String legalName, String displayName,
                         String exchange, String sector, String industry, String website, List<String> sourceSet,
                         String reviewer, String reason, String ticker) {
    }
}
