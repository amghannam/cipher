package com.cipher.container;

import java.nio.file.Path;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;


import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EntryPathTest {

    @ParameterizedTest
    @ValueSource(strings = {"", "/", "/etc/passwd", "a/", "a//b", ".", "..", "../a", "a/../b", "a/..", "a/./b",
            "C:/a", "C:", "a\\b", "..\\a", "\\\\server\\share", "a:stream", "a*", "a?", "a\"", "a<", "a>", "a|",
            "a\u0000b", "a\nb", "a\u007F", " ", "a ", "a.", "...", "CON", "con.txt", "nul", "NUL .txt", "COM1",
            "lpt9.log", "COM\u00B9", "CONIN$", "a/AUX/b", "\uD800"})
    void unsafePathsAreRejected(String path) {
        assertThrows(IllegalArgumentException.class, () -> EntryPath.parse(path));
    }

    @ParameterizedTest
    @ValueSource(strings = {"a.txt", ".gitignore", "a/b/c", "..a", "a..b", "console.txt", "COM10", "COM", " a",
            "\u65E5\u672C\u8A9E/\u0444\u0430\u0439\u043B.txt", "\uD83D\uDD12.pdf", "a'b (1) [2] {3} #%&.txt"})
    void ordinaryPathsAreAccepted(String path) {
        assertEquals(path, assertDoesNotThrow(() -> EntryPath.parse(path)).toString());
    }

    @Test
    void longestNameIsAccepted() {
        assertTrue(EntryPath.isSafeName("a".repeat(EntryPath.MAXIMUM_NAME_LENGTH)));
        assertFalse(EntryPath.isSafeName("a".repeat(EntryPath.MAXIMUM_NAME_LENGTH + 1)));
    }

    @Test
    void excessivelyLongPathsAreRejected() {
        var longPath = "a/".repeat(EntryPath.MAXIMUM_LENGTH_BYTES / 2) + "a";

        assertThrows(IllegalArgumentException.class, () -> EntryPath.parse(longPath));
    }

    @Test
    void resolvedPathStaysInsideDirectory(@TempDir Path directory) {
        Path resolved = EntryPath.parse("a/b.txt").resolveAgainst(directory);

        assertTrue(resolved.startsWith(directory));
        assertEquals(directory.resolve("a").resolve("b.txt"), resolved);
    }

    @Test
    void parentOfNestedAndTopLevelEntries() {
        assertEquals(Optional.of(EntryPath.parse("a/b")), EntryPath.parse("a/b/c").parent());
        assertEquals(Optional.empty(), EntryPath.parse("a").parent());
    }
}
