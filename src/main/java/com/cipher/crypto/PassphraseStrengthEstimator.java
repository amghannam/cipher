package com.cipher.crypto;

import java.util.ArrayList;
import java.util.List;

/**
 * Estimates passphrase strength from the structure of the text.
 *
 * <p>The text is divided into runs of letters, digits, and other characters. Letter runs are treated as likely words,
 * and repetitions, sequences, and very common words contribute almost nothing. The result is a heuristic that leans
 * toward caution. It cannot recognize personal information or quotations, and it is not a measurement of security.
 */
public final class PassphraseStrengthEstimator {

    private static final double BITS_PER_LETTER = 4.7;
    private static final double BITS_PER_MIXED_CASE_LETTER = 5.7;
    private static final double BITS_PER_DIGIT = 3.3;
    private static final double BITS_PER_OTHER_CHARACTER = 5.0;
    private static final double BITS_PER_WORD = 11;
    private static final double BITS_PER_LETTER_BEYOND_TYPICAL_WORD = 2;
    private static final double BITS_PER_PATTERN = 3;
    private static final double BITS_PER_REPETITION = 1;
    private static final int LARGEST_DIGIT = 9;
    private static final int SHORTEST_WORD = 3;
    private static final int TYPICAL_WORD_LENGTH = 6;
    private static final List<String> COMMON_WORDS = List.of(
            "password", "passphrase", "passwort", "qwerty", "qwertz", "azerty", "asdf", "asdfgh", "letmein", "welcome",
            "admin", "administrator", "iloveyou", "dragon", "monkey", "football", "baseball", "master", "sunshine",
            "princess", "superman", "batman", "secret", "login", "hello", "cipher", "changeme", "test", "user");

    private PassphraseStrengthEstimator() {
        // Prevents instantiation because estimation is stateless.
    }

    /**
     * Rates a passphrase.
     *
     * @param passphrase the passphrase, which is neither modified nor retained
     * @return the rating
     */
    public static PassphraseStrength estimate(Passphrase passphrase) {
        List<Run> runs = Run.split(passphrase.characters());
        double bits = 0;
        for (int i = 0; i < runs.size(); i++) {
            Run run = runs.get(i);
            boolean repeated = runs.subList(0, i).stream().anyMatch(run::hasSameText);
            bits += repeated ? BITS_PER_REPETITION : estimateBits(run);
        }

        return PassphraseStrength.fromBits(bits);
    }

    private static double estimateBits(Run run) {
        if (run.length() >= SHORTEST_WORD && (run.isSequence() || run.isCommonWord())) {
            return BITS_PER_PATTERN;
        }

        return switch (run.kind()) {
            case LETTERS -> estimateLetterBits(run);
            case DIGITS -> run.length() * BITS_PER_DIGIT;
            case OTHER -> run.length() * BITS_PER_OTHER_CHARACTER;
        };
    }

    private static double estimateLetterBits(Run run) {
        if (run.hasIrregularCase()) {
            return run.length() * BITS_PER_MIXED_CASE_LETTER;
        }

        int lettersBeyondTypicalWord = Math.max(0, run.length() - TYPICAL_WORD_LENGTH);
        double asWord = BITS_PER_WORD + lettersBeyondTypicalWord * BITS_PER_LETTER_BEYOND_TYPICAL_WORD;
        return Math.min(run.length() * BITS_PER_LETTER, asWord);
    }

    private enum Kind {
        LETTERS, DIGITS, OTHER;

        private static Kind of(char character) {
            if (Character.isLetter(character)) {
                return LETTERS;
            }

            return Character.isDigit(character) ? DIGITS : OTHER;
        }
    }

    /**
     * A view of adjacent characters of the same kind. It copies nothing out of the passphrase buffer.
     */
    private record Run(char[] text, int start, int end, Kind kind) {

        private static List<Run> split(char[] text) {
            List<Run> runs = new ArrayList<>();
            int start = 0;
            for (int i = 1; i <= text.length; i++) {
                if (i == text.length || Kind.of(text[i]) != Kind.of(text[start])) {
                    runs.add(new Run(text, start, i, Kind.of(text[start])));
                    start = i;
                }
            }

            return runs;
        }

        private int length() {
            return end - start;
        }

        private boolean hasSameText(Run other) {
            if (length() != other.length()) {
                return false;
            }

            for (int i = 0; i < length(); i++) {
                if (text[start + i] != text[other.start + i]) {
                    return false;
                }
            }

            return true;
        }

        /**
         * Recognizes constant steps such as {@code aaaa}, {@code 7890}, and {@code fedc}.
         */
        private boolean isSequence() {
            int step = stepTo(start + 1);
            for (int i = start + 2; i < end; i++) {
                if (stepTo(i) != step) {
                    return false;
                }
            }

            return Math.abs(step) <= 1;
        }

        /**
         * Returns the distance from the previous character, where nine and zero count as neighbors.
         */
        private int stepTo(int position) {
            int step = text[position] - text[position - 1];
            boolean wrapsAround = kind == Kind.DIGITS && Math.abs(step) == LARGEST_DIGIT;
            return wrapsAround ? -Integer.signum(step) : step;
        }

        private boolean isCommonWord() {
            return COMMON_WORDS.stream().anyMatch(this::equalsIgnoringCase);
        }

        private boolean equalsIgnoringCase(String word) {
            if (word.length() != length()) {
                return false;
            }

            for (int i = 0; i < length(); i++) {
                if (Character.toLowerCase(text[start + i]) != word.charAt(i)) {
                    return false;
                }
            }

            return true;
        }

        private boolean hasIrregularCase() {
            int upperCaseAfterFirst = 0;
            for (int i = start + 1; i < end; i++) {
                if (Character.isUpperCase(text[i])) {
                    upperCaseAfterFirst++;
                }
            }

            return upperCaseAfterFirst > 0 && upperCaseAfterFirst < length() - 1;
        }
    }
}
