package com.cipher.crypto;

import java.nio.CharBuffer;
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

    private static final int ZERO_WIDTH_NON_JOINER = 0x200C;
    private static final int ZERO_WIDTH_JOINER = 0x200D;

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
        var characters = new char[normalized.length()];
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
     * Returns whether this passphrase starts or ends with a space, which is part of it but easily overlooked.
     *
     * @return {@code true} if there is a space at either end
     */
    public boolean hasSurroundingSpace() {
        return !isEmpty() && (isSpace(characters[0]) || isSpace(characters[characters.length - 1]));
    }

    /**
     * Returns whether this passphrase contains a character that cannot be seen or told apart from an ordinary space.
     *
     * <p>Such characters are usually pasted by accident, and nobody would type them again. The two joiners that connect
     * emoji and the letters of some languages do not count.
     *
     * @return {@code true} if there is an invisible character or an unusual space
     */
    public boolean hasInvisibleCharacter() {
        requireOpen();
        return CharBuffer.wrap(characters).codePoints().anyMatch(Passphrase::isInvisible);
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

    private static boolean isInvisible(int character) {
        return switch (Character.getType(character)) {
            case Character.SPACE_SEPARATOR -> character != ' ';
            case Character.FORMAT -> character != ZERO_WIDTH_JOINER && character != ZERO_WIDTH_NON_JOINER;
            case Character.CONTROL, Character.LINE_SEPARATOR, Character.PARAGRAPH_SEPARATOR, Character.SURROGATE,
                 Character.UNASSIGNED -> true;
            default -> false;
        };
    }

    private static boolean isSpace(char character) {
        return Character.isWhitespace(character) || Character.isSpaceChar(character);
    }

    private void requireOpen() {
        if (closed) {
            throw new IllegalStateException("The passphrase was already cleared");
        }
    }
}
