package dev.stocktokendesk.market.activity;

import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Arrays;

/**
 * Supported activity windows and their public labels.
 */
public enum PoolActivityWindow {
    DAY(PoolActivityDefaults.DEFAULT_WINDOW_LABEL, Duration.ofDays(1)),
    WEEK(PoolActivityDefaults.WEEK_WINDOW_LABEL, Duration.ofDays(7));

    public static final PoolActivityWindow RECENT_ACTIVITY = DAY;

    private final String label;
    private final Duration duration;

    PoolActivityWindow(String label, Duration duration) {
        this.label = label;
        this.duration = duration;
    }

    static String supportedLabels() {
        StringBuilder labels = new StringBuilder();
        for (PoolActivityWindow candidate : values()) {
            if (!labels.isEmpty()) labels.append(" or ");
            labels.append(candidate.label());
        }
        return labels.toString();
    }

    static PoolActivityWindow parse(String value) {
        for (PoolActivityWindow candidate : values()) {
            if (candidate.label.equals(value)) {
                return candidate;
            }
        }
        throw new IllegalArgumentException(PoolActivityValidationMessages.UNSUPPORTED_WINDOW_PREFIX + value);
    }

    String label() {
        return label;
    }

    int hours() {
        return Math.toIntExact(duration.toHours());
    }

    public Duration duration() {
        return duration;
    }

    public boolean matches(Duration candidate) {
        return duration.equals(candidate);
    }

    public Instant recentIndexWindowEnd(Instant requestEnd) {
        return requestEnd.truncatedTo(ChronoUnit.HOURS);
    }

    public Instant recentIndexWindowStart(Instant requestEnd) {
        return recentIndexWindowEnd(requestEnd).minus(duration);
    }
}
