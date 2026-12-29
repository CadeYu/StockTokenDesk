package dev.stocktokendesk.market.activity;

import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Arrays;
import java.util.stream.Collectors;

/**
 * Supported activity windows and their public labels.
 */
public enum PoolActivityWindow {
    DAY(PoolActivityDefaults.DEFAULT_WINDOW_LABEL, Duration.ofDays(1)),
    WEEK(PoolActivityDefaults.WEEK_WINDOW_LABEL, Duration.ofDays(7));

    private static final int HOUR_SECONDS = Math.toIntExact(Duration.ofHours(1).getSeconds());

    private final String label;
    private final Duration duration;

    PoolActivityWindow(String label, Duration duration) {
        this.label = label;
        this.duration = duration;
    }

    static String supportedLabels() {
        return Arrays.stream(values())
                .map(PoolActivityWindow::label)
                .collect(Collectors.joining(" or "));
    }

    static PoolActivityWindow parse(String value) {
        for (PoolActivityWindow candidate : values()) {
            if (candidate.label.equals(value)) {
                return candidate;
            }
        }
        throw new IllegalArgumentException("Unsupported activity window: " + value);
    }

    static int hourSeconds() {
        return HOUR_SECONDS;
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
