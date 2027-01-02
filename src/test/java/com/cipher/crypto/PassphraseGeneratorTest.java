package com.cipher.crypto;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.random.RandomGenerator;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;


import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PassphraseGeneratorTest {

    private static final Path WORD_LIST = Path.of("src/main/resources/wordlists/eff-large.txt");

    @Test
    void wordListIsComplete() throws IOException {
        List<String> words = Files.readAllLines(WORD_LIST);

        assertEquals(7_776, words.size());
        assertEquals(words.size(), new HashSet<>(words).size());
        assertTrue(words.stream().allMatch(word -> word.matches("[a-z-]{3,9}")));
    }

    @Test
    void randomNumbersSelectWords() {
        RandomGenerator zeros = () -> 0;

        String passphrase = new PassphraseGenerator(zeros).generate();

        assertEquals("abacus abacus abacus abacus abacus abacus", passphrase);
    }

    @RepeatedTest(20)
    void passphraseConsistsOfListedWords() throws IOException {
        List<String> words = List.of(new PassphraseGenerator().generate().split(" "));

        assertEquals(PassphraseGenerator.WORD_COUNT, words.size());
        assertTrue(Files.readAllLines(WORD_LIST).containsAll(words));
    }

    @Test
    void passphrasesDiffer() {
        var generator = new PassphraseGenerator();

        assertNotEquals(generator.generate(), generator.generate());
    }
}
