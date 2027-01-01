package com.cipher.ui;

import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/**
 * Formats values for display in American English.
 */
public final class DisplayFormat {

    private static final int BYTES_PER_UNIT = 1024;
    private static final String[] UNITS = {"KB", "MB", "GB", "TB", "PB", "EB"};
    private static final DateTimeFormatter TIMESTAMP = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss", Locale.US);

    private DisplayFormat() {
        // Prevents instantiation because formatting is stateless.
    }

    /**
     * Formats an amount of data with binary units, as Windows Explorer does.
     *
     * @param bytes the number of bytes
     * @return the formatted amount, such as {@code 24.8 MB}
     */
    public static String bytes(long bytes) {
        if (bytes < BYTES_PER_UNIT) {
            return count(bytes, "byte");
        }

        double value = bytes;
        int unit = -1;
        while (value >= BYTES_PER_UNIT && unit < UNITS.length - 1) {
            value /= BYTES_PER_UNIT;
            unit++;
        }

        return String.format(Locale.US, "%.1f %s", value, UNITS[unit]);
    }

    /**
     * Formats a number of things.
     *
     * @param count    the number
     * @param singular the singular noun, whose plural must end in <i>s</i>
     * @return the formatted count, such as {@code 1,204 items}
     */
    public static String count(long count, String singular) {
        return String.format(Locale.US, "%,d %s", count, count == 1 ? singular : singular + "s");
    }

    /**
     * Formats a duration.
     *
     * @param duration the duration
     * @return tenths of a second below one minute, and otherwise hours, minutes, and seconds
     */
    public static String duration(Duration duration) {
        if (duration.toMinutes() == 0) {
            return String.format(Locale.US, "%.1f s", duration.toMillis() / (double) Duration.ofSeconds(1).toMillis());
        }

        if (duration.toHours() == 0) {
            return String.format(Locale.US, "%d min %02d s", duration.toMinutes(), duration.toSecondsPart());
        }

        return String.format(Locale.US, "%d h %02d min", duration.toHours(), duration.toMinutesPart());
    }

    /**
     * Formats an estimated duration without suggesting more precision than an estimate has.
     *
     * @param duration the duration
     * @return whole seconds below one minute, and otherwise the same as {@link #duration(Duration)}
     */
    public static String estimate(Duration duration) {
        return duration.toMinutes() == 0 ? Math.max(1, duration.toSeconds()) + " s" : duration(duration);
    }

    /**
     * Formats the time left in a countdown.
     *
     * @param remaining the remaining time
     * @return minutes and seconds, rounded up so that zero appears only at the end
     */
    public static String countdown(Duration remaining) {
        Duration rounded = remaining.plusSeconds(1).minusNanos(1);
        return String.format(Locale.US, "%02d:%02d", rounded.toMinutes(), rounded.toSecondsPart());
    }

    /**
     * Formats a point in time in the time zone of the system.
     *
     * @param instant the point in time
     * @return the local date and time
     */
    public static String timestamp(Instant instant) {
        return TIMESTAMP.format(instant.atZone(ZoneId.systemDefault()));
    }
}
