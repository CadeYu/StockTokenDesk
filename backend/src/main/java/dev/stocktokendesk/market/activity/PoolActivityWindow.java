package dev.stocktokendesk.market.activity;

import java.time.Duration;

/**
 * Supported activity windows and their public labels.
 */
enum PoolActivityWindow {
    DAY("24h", 24),
    WEEK("7d", 7 * 24);

    private final String label;
    private final int hours;

    PoolActivityWindow(String label, int hours) {
        this.label = label;
        this.hours = hours;
    }

    static PoolActivityWindow parse(String value) {
        for (PoolActivityWindow candidate : values()) {
            if (candidate.label.equals(value)) {
                return candidate;
            }
        }
        throw new IllegalArgumentException("Unsupported activity window: " + value);
    }

    String label() {
        return label;
    }

    int hours() {
        return hours;
    }

    Duration duration() {
        return Duration.ofHours(hours);
    }
}
