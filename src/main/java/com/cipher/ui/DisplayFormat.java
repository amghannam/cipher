package com.cipher.ui;

import com.cipher.operation.OperationOutcome;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Optional;
import java.util.function.Function;

/**
 * Formats values for display in American English.
 */
public final class DisplayFormat {

    /**
     * The text that stands for a value that is not known.
     */
    public static final String UNKNOWN = "\u2014";

    private static final int BYTES_PER_UNIT = 1024;
    private static final double LARGEST_VALUE = 1023.95; // From here on, a unit would be rounded to 1024.0.
    private static final double TENTH_MILLIS = 100;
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
        while (value >= LARGEST_VALUE && unit < UNITS.length - 1) {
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
        return number(count) + " " + plural(count, singular);
    }

    /**
     * Formats a whole number with separators, such as {@code 1,024}.
     *
     * @param number the number
     * @return the formatted number
     */
    public static String number(long number) {
        return String.format(Locale.US, "%,d", number);
    }

    /**
     * Returns the form of a noun that suits a number.
     *
     * @param count    the number
     * @param singular the singular form of a regular English noun
     * @return the singular or plural form
     */
    public static String plural(long count, String singular) {
        return count == 1 ? singular : singular + "s";
    }

    /**
     * Formats what an operation has processed, such as {@code 3 items, 1.5 MB}.
     *
     * @param outcome the result of the operation
     * @return the formatted totals
     */
    public static String totals(OperationOutcome outcome) {
        return count(outcome.itemCount(), "item") + ", " + bytes(outcome.processedBytes());
    }

    /**
     * Formats a fraction in whole percent, rounded down so that 100% means completion.
     *
     * @param fraction a value from 0 to 1
     * @return the formatted percentage
     */
    public static String percentage(double fraction) {
        return (int) (fraction * 100) + "%";
    }

    /**
     * Formats a value that may not be known.
     *
     * @param <T>    the type of the value
     * @param value  the value
     * @param format the function that formats it
     * @return the formatted value, or {@link #UNKNOWN}
     */
    public static <T> String orUnknown(Optional<T> value, Function<T, String> format) {
        return value.map(format).orElse(UNKNOWN);
    }

    /**
     * Formats a duration.
     *
     * @param duration the duration
     * @return tenths of a second below one minute, and otherwise hours, minutes, and seconds
     */
    public static String duration(Duration duration) {
        long tenths = Math.round(duration.toMillis() / TENTH_MILLIS);
        var rounded = Duration.ofMillis(Math.round(tenths * TENTH_MILLIS));
        if (rounded.toMinutes() == 0) {
            return String.format(Locale.US, "%d.%d s", tenths / 10, tenths % 10);
        }

        if (rounded.toHours() == 0) {
            return String.format(Locale.US, "%d min %02d s", rounded.toMinutes(), rounded.toSecondsPart());
        }

        return String.format(Locale.US, "%d h %02d min", rounded.toHours(), rounded.toMinutesPart());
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
