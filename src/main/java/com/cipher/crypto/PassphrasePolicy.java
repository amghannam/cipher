package com.cipher.crypto;

import java.util.Optional;

/**
 * The rules for passphrases of new containers. Existing containers accept any passphrase that matches.
 *
 * <p>A passphrase has to be long enough, and it must not be predictable. To find that out, the text is divided into
 * parts. Every repetition, sequence, row of neighboring keys, and common word is one part, whatever its length, and so
 * is every other character. A passphrase with too few parts is as easy to guess as a very short one. Passphrases that
 * are merely weak are accepted, because {@link PassphraseStrengthEstimator} already warns about them.
 */
public final class PassphrasePolicy {

    /**
     * The fewest characters in a passphrase.
     */
    public static final int MINIMUM_LENGTH = 12;

    /**
     * The most characters in a passphrase. Longer text was probably pasted by mistake, and takes long to examine.
     */
    public static final int MAXIMUM_LENGTH = 1_000;

    private static final int MINIMUM_PARTS = 6;

    private PassphrasePolicy() {
        // Prevents instantiation because the rules are stateless.
    }

    /**
     * Examines a passphrase for a new container.
     *
     * @param passphrase the passphrase, which is neither modified nor retained
     * @return the reason to reject it, or an empty result if it is acceptable
     */
    public static Optional<PassphraseProblem> problemOf(Passphrase passphrase) {
        int length = passphrase.length();
        if (length < MINIMUM_LENGTH) {
            return Optional.of(PassphraseProblem.TOO_SHORT);
        }

        if (length > MAXIMUM_LENGTH) {
            return Optional.of(PassphraseProblem.TOO_LONG);
        }

        return isPredictable(passphrase) ? Optional.of(PassphraseProblem.PREDICTABLE) : Optional.empty();
    }

    /**
     * Returns whether a passphrase has too few parts.
     *
     * @param passphrase the passphrase
     * @return {@code true} if little more than patterns remains
     */
    static boolean isPredictable(Passphrase passphrase) {
        int length = passphrase.characters().length;
        var text = new PredictableText(passphrase.characters());
        int position = 0;
        int parts = 0;
        while (position < length && parts < MINIMUM_PARTS) {
            int known = Math.max(text.patternLengthAt(position), text.repetitionLengthAt(position));
            position += Math.max(1, known);
            parts++;
        }

        return parts < MINIMUM_PARTS;
    }
}
