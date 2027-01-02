package com.cipher.crypto;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.List;
import java.util.random.RandomGenerator;
import java.util.stream.Collectors;

/**
 * Generates passphrases from words that are chosen independently and uniformly at random.
 *
 * <p>The words come from the large word list of the Electronic Frontier Foundation. Its 7,776 entries contribute about
 * 12.9 bits each, so a passphrase has about 77 bits of entropy, even for someone who knows the list and this class.
 */
public final class PassphraseGenerator {

    /**
     * The number of words in a generated passphrase.
     */
    public static final int WORD_COUNT = 6;

    private static final String WORD_LIST = "/wordlists/eff-large.txt";
    private static final String SEPARATOR = " ";

    private final List<String> words = loadWords();
    private final RandomGenerator random;

    /**
     * Creates a generator that uses a cryptographically strong source of randomness.
     *
     * @throws UncheckedIOException if the word list cannot be read
     */
    public PassphraseGenerator() {
        this(new SecureRandom());
    }

    /**
     * Creates a generator with a specific source of randomness, so that tests can predict the result.
     *
     * @param random the source of randomness
     */
    PassphraseGenerator(RandomGenerator random) {
        this.random = random;
    }

    /**
     * Generates a passphrase.
     *
     * <p>The result is a string rather than a {@link Passphrase}, because it exists to be displayed and copied. Both
     * require strings, which the Java runtime does not allow to be cleared.
     *
     * @return the words, separated by single spaces
     */
    public String generate() {
        return random.ints(WORD_COUNT, 0, words.size())
                .mapToObj(words::get)
                .collect(Collectors.joining(SEPARATOR));
    }

    private static List<String> loadWords() {
        try (var reader = new BufferedReader(new InputStreamReader(
                PassphraseGenerator.class.getResourceAsStream(WORD_LIST), StandardCharsets.US_ASCII))) {
            return reader.lines().toList();
        } catch (IOException e) {
            throw new UncheckedIOException("The word list could not be read", e);
        }
    }
}
