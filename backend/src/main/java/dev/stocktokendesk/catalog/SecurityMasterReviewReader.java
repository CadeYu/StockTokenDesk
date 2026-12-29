package dev.stocktokendesk.catalog;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import dev.stocktokendesk.catalog.SecurityMasterReview.Event;
import dev.stocktokendesk.catalog.SecurityMasterReviewMapper.EventRow;
import dev.stocktokendesk.catalog.SecurityMasterReviewMapper.QueueRow;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.springframework.dao.DataAccessException;

final class SecurityMasterReviewReader {
    private final SecurityMasterReviewMapper reviewMapper;
    private final ObjectMapper objectMapper;

    SecurityMasterReviewReader(SecurityMasterReviewMapper reviewMapper, ObjectMapper objectMapper) {
        this.reviewMapper = reviewMapper;
        this.objectMapper = objectMapper;
    }

    List<SecurityMasterReview> queue() throws SQLException {
        List<QueueRow> candidates = candidates();
        if (candidates.isEmpty()) return List.of();
        try {
            ReviewHistory<Event> history = new ReviewHistory<>();
            for (EventRow row : reviewMapper.queueEvents()) {
                history.add(row.chainId(), row.contractAddress(), toEvent(row));
            }
            List<SecurityMasterReview> reviews = new ArrayList<>();
            for (QueueRow row : candidates) reviews.add(toReview(row, history.forAsset(row.chainId(), row.contractAddress())));
            return List.copyOf(reviews);
        } catch (DataAccessException failure) {
            throw new SQLException(SecurityMasterReviewMessages.QUEUE_FAILURE, failure);
        }
    }

    List<QueueRow> candidates() throws SQLException {
        try {
            return reviewMapper.queue();
        } catch (DataAccessException failure) {
            throw new SQLException(SecurityMasterReviewMessages.QUEUE_FAILURE, failure);
        }
    }

    SecurityMasterReview find(int chainId, String address) throws SQLException {
        try {
            QueueRow row = reviewMapper.find(chainId, address);
            if (row == null) {
                throw CatalogReviewFailures.securityMasterCandidateNotFound();
            }
            return toReview(row);
        } catch (DataAccessException failure) {
            throw new SQLException(SecurityMasterReviewMessages.LOOKUP_FAILURE, failure);
        }
    }

    SecurityMasterReview toReview(QueueRow row) {
        List<Event> events = new ArrayList<>();
        for (EventRow event : reviewMapper.events(row.chainId(), row.contractAddress())) events.add(toEvent(event));
        return toReview(row, List.copyOf(events));
    }

    private SecurityMasterReview toReview(QueueRow row, List<Event> events) {
        return new SecurityMasterReview(row.chainId(), row.contractAddress(), row.ticker(), row.tokenName(),
                row.candidateStatus(), row.candidateCik(),
                row.candidateLegalName(), row.fundRegistrantCik(), row.fundSeriesId(), row.fundClassId(),
                name(row.fundQualityStatus()), name(row.securityType()), row.cik(), row.legalName(), row.displayName(),
                row.exchange(), row.sector(), row.industry(), row.website(), parseSourceSet(row.sourceSetJson()),
                row.reviewStatus(), row.reviewer(), row.reason(), instant(row.reviewedAt()), instant(row.updatedAt()),
                events);
    }

    private Event toEvent(EventRow row) {
        return new Event(row.eventId(), name(row.previousStatus()), row.nextStatus(),
                row.reviewer(), row.reason(), instant(row.occurredAt()));
    }

    List<String> parseSourceSet(String value) {
        try {
            return objectMapper.readValue(value, objectMapper.getTypeFactory().constructCollectionType(List.class, String.class));
        } catch (JsonProcessingException failure) {
            throw new IllegalStateException(SecurityMasterReviewMessages.INVALID_SOURCE_SET, failure);
        }
    }

    private static Instant instant(Timestamp value) {
        return value == null ? null : value.toInstant();
    }

    private static String name(Enum<?> value) {
        return value == null ? null : value.name();
    }
}
