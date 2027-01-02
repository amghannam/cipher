package com.cipher.crypto;

import java.util.List;
import java.util.function.IntPredicate;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * Finds the parts of a text that are easy to guess: sequences, neighboring keys, common words, and repetitions.
 *
 * <p>Letter case is ignored. The text is neither modified nor copied.
 */
final class PredictableText {

    /**
     * The fewest characters that count as a pattern, because shorter ones are part of most ordinary words.
     */
    private static final int SHORTEST_PATTERN = 3;

    private static final int LARGEST_DIGIT = 9;
    private static final List<String> COMMON_WORDS = List.of(
            "password", "passw0rd", "p@ssword", "p@ssw0rd", "passphrase", "passwort", "letmein", "welcome", "admin",
            "administrator", "iloveyou", "dragon", "monkey", "football", "baseball", "master", "sunshine", "princess",
            "superman", "batman", "secret", "login", "hello", "cipher", "changeme", "test", "user");

    /**
     * Neighboring keys on English, German, and French keyboards, in both directions.
     */
    private static final List<String> KEY_ROWS = Stream.of(
                    "qwertyuiop", "asdfghjkl", "zxcvbnm", "qwertzuiop", "yxcvbnm", "azertyuiop", "qsdfghjklm", "wxcvbn",
                    "!@#$%^&*()", "1q2w3e4r5t6y7u8i9o0p", "1qaz2wsx3edc4rfv5tgb6yhn7ujm", "qazwsxedcrfvtgbyhnujm")
            .flatMap(row -> Stream.of(row, new StringBuilder(row).reverse().toString()))
            .toList();

    private final char[] text;

    /**
     * Creates a view of a text.
     *
     * @param text the text
     */
    PredictableText(char[] text) {
        this.text = text;
    }

    /**
     * Returns the length of the longest sequence, row of neighboring keys, or common word at a position.
     *
     * @param start the position
     * @return the number of characters, or 0 if no pattern starts there
     */
    int patternLengthAt(int start) {
        int sequence = Math.max(sequenceLengthAt(start, 1), sequenceLengthAt(start, -1));
        return ignoreShort(Math.max(sequence, Math.max(keyRowLengthAt(start), commonWordLengthAt(start))));
    }

    /**
     * Returns the length of the longest part at a position that already occurred before it.
     *
     * @param start the position
     * @return the number of characters, or 0 if nothing is repeated there
     */
    int repetitionLengthAt(int start) {
        return ignoreShort(IntStream.range(0, start).map(earlier -> commonLength(earlier, start)).max().orElse(0));
    }

    /**
     * Measures text in which every character equals the previous one or follows it, such as {@code aaaa}, {@code 7890},
     * and {@code aabbcc}.
     */
    private int sequenceLengthAt(int start, int direction) {
        int next = start + 1;
        return 1 + countLeading(text.length - next, offset -> {
            int step = stepTo(next + offset);
            return step == 0 || step == direction;
        });
    }

    /**
     * Returns the distance from the previous character, where nine and zero count as neighbors.
     */
    private int stepTo(int position) {
        int step = characterAt(position) - characterAt(position - 1);
        boolean digits = Character.isDigit(text[position]) && Character.isDigit(text[position - 1]);
        return digits && Math.abs(step) == LARGEST_DIGIT ? -Integer.signum(step) : step;
    }

    private int keyRowLengthAt(int start) {
        char first = characterAt(start);
        return KEY_ROWS.stream()
                .filter(row -> row.indexOf(first) >= 0)
                .mapToInt(row -> commonLength(start, row.substring(row.indexOf(first))))
                .max()
                .orElse(0);
    }

    private int commonWordLengthAt(int start) {
        return COMMON_WORDS.stream()
                .filter(word -> commonLength(start, word) == word.length())
                .mapToInt(String::length)
                .max()
                .orElse(0);
    }

    private int commonLength(int start, String sample) {
        int limit = Math.min(sample.length(), text.length - start);
        return countLeading(limit, offset -> characterAt(start + offset) == sample.charAt(offset));
    }

    private int commonLength(int earlier, int start) {
        return countLeading(
                text.length - start, offset -> characterAt(earlier + offset) == characterAt(start + offset));
    }

    private char characterAt(int position) {
        return Character.toLowerCase(text[position]);
    }

    private static int countLeading(int limit, IntPredicate matches) {
        int count = 0;
        while (count < limit && matches.test(count)) {
            count++;
        }

        return count;
    }

    private static int ignoreShort(int length) {
        return length < SHORTEST_PATTERN ? 0 : length;
    }
}
