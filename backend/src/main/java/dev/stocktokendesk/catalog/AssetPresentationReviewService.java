package dev.stocktokendesk.catalog;

import dev.stocktokendesk.api.ApiMessages;
import dev.stocktokendesk.catalog.AssetPresentationReview.Event;
import dev.stocktokendesk.catalog.AssetPresentationReviewMapper.EventRow;
import dev.stocktokendesk.catalog.AssetPresentationReviewMapper.QueueRow;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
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
            List<QueueRow> candidates = mapper.queue();
            if (candidates.isEmpty()) return List.of();
            ReviewHistory<Event> history = new ReviewHistory<>();
            for (EventRow row : mapper.queueEvents()) {
                history.add(row.chainId(), row.contractAddress(), toEvent(row));
            }
            List<AssetPresentationReview> reviews = new ArrayList<>();
            for (QueueRow row : candidates) reviews.add(toReview(row, history.forAsset(row.chainId(), row.contractAddress())));
            return List.copyOf(reviews);
        } catch (DataAccessException failure) {
            throw new SQLException(AssetPresentationReviewMessages.QUEUE_FAILURE, failure);
        }
    }

    AssetPresentationReview find(int chainId, String address) throws SQLException {
        String normalizedAddress = normalizeAddress(address);
        try {
            QueueRow row = mapper.find(chainId, normalizedAddress);
            if (row == null) {
                throw new ResponseStatusException(HttpStatus.NOT_FOUND, AssetPresentationReviewMessages.ASSET_PRESENTATION_NOT_FOUND);
            }
            return withHistory(row);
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
                if (!currentStatus.canTransitionTo(targetStatus)) {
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

    private AssetPresentationReview findUnchecked(int chainId, String address) {
        QueueRow row = mapper.find(chainId, address);
        if (row == null) {
            throw new IllegalStateException(AssetPresentationReviewMessages.REVIEW_STATE_DISAPPEARED);
        }
        return withHistory(row);
    }

    private AssetPresentationReview withHistory(QueueRow row) {
        List<Event> events = new java.util.ArrayList<>();
        for (EventRow event : mapper.events(row.chainId(), row.contractAddress())) events.add(toEvent(event));
        return toReview(row, List.copyOf(events));
    }

    private static Event toEvent(EventRow event) {
        // Initial migration events have no preceding review state.
        String previous = event.previousStatus() == null ? null : event.previousStatus().name();
        return new Event(event.eventId(), previous, event.nextStatus(), event.reviewer(), event.reason(),
                event.occurredAt().toInstant());
    }

    private static AssetPresentationReview toReview(QueueRow row, List<Event> history) {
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
