package dev.stocktokendesk.catalog;

import dev.stocktokendesk.api.ApiMessages;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

final class AssetPresentationReviewService {
    private static final int EXPECTED_SINGLE_ROW_COUNT = 1;
    private final AssetPresentationReviewMapper mapper;
    private final TransactionTemplate transactions;
    private final Clock clock;
    private final String adminToken;

    AssetPresentationReviewService(AssetPresentationReviewMapper mapper, TransactionTemplate transactions,
                                   Clock clock, String adminToken) {
        this.mapper = mapper;
        this.transactions = transactions;
        this.clock = clock;
        this.adminToken = adminToken == null ? "" : adminToken;
    }

    boolean isAuthorized(String token) {
        return !adminToken.isBlank() && token != null && adminToken.equals(token);
    }

    List<AssetPresentationReview> queue() throws SQLException {
        try {
            List<AssetPresentationReview> reviews = new java.util.ArrayList<>();
            for (AssetPresentationReviewMapper.QueueRow row : mapper.queue()) {
                reviews.add(toReview(row, mapper.events(row.chainId(), row.contractAddress())));
            }
            return reviews;
        } catch (DataAccessException failure) {
            throw new SQLException(AssetPresentationReviewMessages.QUEUE_FAILURE, failure);
        }
    }

    AssetPresentationReview find(int chainId, String address) throws SQLException {
        String normalizedAddress = normalizeAddress(address);
        try {
            AssetPresentationReviewMapper.QueueRow row = null;
            for (AssetPresentationReviewMapper.QueueRow candidate : mapper.queue()) {
                if (candidate.chainId() == chainId && candidate.contractAddress().equals(normalizedAddress)) {
                    row = candidate;
                    break;
                }
            }
            if (row == null) {
                throw new ResponseStatusException(HttpStatus.NOT_FOUND, AssetPresentationReviewMessages.ASSET_PRESENTATION_NOT_FOUND);
            }
            return toReview(row, mapper.events(chainId, normalizedAddress));
        } catch (DataAccessException failure) {
            throw new SQLException(AssetPresentationReviewMessages.LOOKUP_FAILURE, failure);
        }
    }

    AssetPresentationReview review(int chainId, String address, AssetPresentation.ReviewStatus targetStatus,
                                   String reviewer, String reason) throws SQLException {
        String normalizedAddress = normalizeAddress(address);
        String normalizedReviewer = requireText(reviewer, AssetPresentationReviewMessages.REVIEWER_REQUIRED);
        String normalizedReason = requireText(reason, AssetPresentationReviewMessages.REVIEW_REASON_REQUIRED);
        try {
            AssetPresentationReview result = transactions.execute(status -> {
                String currentValue = mapper.currentStatus(chainId, normalizedAddress);
                if (currentValue == null) {
                    throw new ResponseStatusException(HttpStatus.NOT_FOUND, AssetPresentationReviewMessages.ASSET_PRESENTATION_NOT_FOUND);
                }
                AssetPresentation.ReviewStatus currentStatus =
                        AssetPresentation.ReviewStatus.fromDatabase(currentValue);
                if (!canTransition(currentStatus, targetStatus)) {
                    throw new ResponseStatusException(HttpStatus.CONFLICT,
                            AssetPresentationReviewMessages.invalidTransition(currentStatus, targetStatus));
                }
                Timestamp now = Timestamp.from(Instant.now(clock));
                int updated = mapper.updateCurrent(chainId, normalizedAddress, targetStatus.name(), now, normalizedReviewer);
                int inserted = mapper.insertEvent(chainId, normalizedAddress, currentStatus.name(), targetStatus.name(),
                        normalizedReviewer, normalizedReason, now);
                if (updated != EXPECTED_SINGLE_ROW_COUNT || inserted != EXPECTED_SINGLE_ROW_COUNT) {
                    throw new IllegalStateException(AssetPresentationReviewMessages.REVIEW_STATE_EVENT_MISMATCH);
                }
                return findUnchecked(chainId, normalizedAddress);
            });
            if (result == null) {
                throw new SQLException(AssetPresentationReviewMessages.REVIEW_RESULT_MISSING);
            }
            return result;
        } catch (DataAccessException failure) {
            throw new SQLException(AssetPresentationReviewMessages.TRANSITION_FAILURE, failure);
        }
    }

    static boolean canTransition(AssetPresentation.ReviewStatus currentStatus,
                                 AssetPresentation.ReviewStatus targetStatus) {
        return switch (currentStatus) {
            case DRAFT -> targetStatus == AssetPresentation.ReviewStatus.APPROVED
                    || targetStatus == AssetPresentation.ReviewStatus.REJECTED;
            case REJECTED -> targetStatus == AssetPresentation.ReviewStatus.DRAFT;
            case APPROVED -> targetStatus == AssetPresentation.ReviewStatus.RETIRED;
            case RETIRED -> targetStatus == AssetPresentation.ReviewStatus.DRAFT;
        };
    }

    private AssetPresentationReview findUnchecked(int chainId, String address) {
        AssetPresentationReviewMapper.QueueRow row = null;
        for (AssetPresentationReviewMapper.QueueRow candidate : mapper.queue()) {
            if (candidate.chainId() == chainId && candidate.contractAddress().equals(address)) {
                row = candidate;
                break;
            }
        }
        if (row == null) {
            throw new IllegalStateException(AssetPresentationReviewMessages.REVIEW_STATE_DISAPPEARED);
        }
        return toReview(row, mapper.events(chainId, address));
    }

    private static AssetPresentationReview toReview(AssetPresentationReviewMapper.QueueRow row,
                                                    List<AssetPresentationReviewMapper.EventRow> events) {
        List<AssetPresentationReview.Event> history = new java.util.ArrayList<>();
        for (AssetPresentationReviewMapper.EventRow event : events) {
            history.add(new AssetPresentationReview.Event(event.eventId(), event.previousStatus().name(),
                    event.nextStatus(), event.reviewer(), event.reason(),
                    event.occurredAt().toInstant()));
        }
        return new AssetPresentationReview(row.chainId(), row.contractAddress(), row.ticker(), row.companyName(),
                row.reviewStatus(), row.sourceName(), row.sourceUrl(),
                toInstant(row.reviewedAt()), row.reviewedBy(), toInstant(row.updatedAt()), history);
    }

    private static Instant toInstant(Timestamp timestamp) {
        return timestamp == null ? null : timestamp.toInstant();
    }

    private static String normalizeAddress(String address) {
        if (!CatalogIdentity.isTokenAddress(address)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, ApiMessages.INVALID_TOKEN_IDENTITY);
        }
        return address.toLowerCase(Locale.ROOT);
    }

    private static String requireText(String value, String message) {
        String normalized = value == null ? "" : value.trim();
        if (normalized.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
        }
        return normalized;
    }
}
