package com.cipher.crypto;

import java.text.Normalizer;
import java.util.Arrays;

/**
 * A passphrase held in a mutable buffer that is overwritten when the passphrase is closed.
 *
 * <p>Passphrases are normalized to Unicode Normalization Form C, so the same text produces the same key regardless of
 * how a keyboard or operating system composes accented characters. The caller that creates a passphrase owns it and
 * must close it. Instances are not thread-safe.
 */
public final class Passphrase implements AutoCloseable {

    /**
     * The fewest characters accepted when a new container is created.
     */
    public static final int MINIMUM_LENGTH = 12;

    private final char[] characters;
    private boolean closed;

    private Passphrase(char[] characters) {
        this.characters = characters;
    }

    /**
     * Creates a passphrase by copying text.
     *
     * <p>Text that is already normalized, which includes all ASCII text, is copied without creating an intermediate
     * string. Other text passes through a short-lived string that the Java runtime does not allow to be cleared.
     *
     * @param text the passphrase text, which the caller remains responsible for clearing
     * @return the passphrase
     */
    public static Passphrase copyOf(CharSequence text) {
        CharSequence normalized = Normalizer.isNormalized(text, Normalizer.Form.NFC)
                ? text
                : Normalizer.normalize(text, Normalizer.Form.NFC);
        char[] characters = new char[normalized.length()];
        for (int i = 0; i < characters.length; i++) {
            characters[i] = normalized.charAt(i);
        }

        return new Passphrase(characters);
    }

    /**
     * Returns the number of Unicode characters in this passphrase.
     *
     * @return the length in code points
     */
    public int length() {
        requireOpen();
        return Character.codePointCount(characters, 0, characters.length);
    }

    /**
     * Returns whether this passphrase contains no characters.
     *
     * @return {@code true} if the passphrase is empty
     */
    public boolean isEmpty() {
        return length() == 0;
    }

    /**
     * Returns whether this passphrase is long enough to protect a new container.
     *
     * @return {@code true} if the passphrase has at least {@value #MINIMUM_LENGTH} characters
     */
    public boolean meetsMinimumLength() {
        return length() >= MINIMUM_LENGTH;
    }

    /**
     * Returns whether another passphrase has the same content.
     *
     * @param other the passphrase to compare with
     * @return {@code true} if both passphrases are identical
     */
    public boolean matches(Passphrase other) {
        requireOpen();
        other.requireOpen();
        return Arrays.equals(characters, other.characters);
    }

    /**
     * Overwrites the passphrase. Closing a passphrase more than once has no effect.
     */
    @Override
    public void close() {
        Arrays.fill(characters, '\0');
        closed = true;
    }

    /**
     * Returns the live buffer so that key derivation can read it without creating another copy.
     *
     * @return the internal characters, which must not be modified or retained
     */
    char[] characters() {
        requireOpen();
        return characters;
    }

    private void requireOpen() {
        if (closed) {
            throw new IllegalStateException("The passphrase was already cleared");
        }
    }
}
