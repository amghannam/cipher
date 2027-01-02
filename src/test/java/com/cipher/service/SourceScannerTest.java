package com.cipher.service;

import com.cipher.container.EntryPath;
import com.cipher.exception.FileProblem;
import com.cipher.exception.FileProcessingException;
import com.cipher.operation.CancellationToken;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledOnOs;
import org.junit.jupiter.api.condition.OS;
import org.junit.jupiter.api.io.TempDir;


import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SourceScannerTest {

    @TempDir
    private Path root;
    private Path selected;
    private Path outside;
    private final SourceScanner scanner = new SourceScanner();

    @BeforeEach
    void createDirectories() throws IOException {
        selected = Files.createDirectory(root.resolve("selected"));
        outside = Files.createDirectory(root.resolve("outside"));
        Files.writeString(selected.resolve("a.txt"), "a");
        Files.writeString(outside.resolve("secret.txt"), "secret");
    }

    @Test
    @EnabledOnOs(OS.WINDOWS)
    void junctionIsSkippedAndCounted() throws IOException, InterruptedException {
        createJunction(selected.resolve("junction"), outside);

        assertOnlyRegularFileIsFound(1);
    }

    @Test
    @EnabledOnOs(OS.WINDOWS)
    void selectedJunctionIsRejected() throws IOException, InterruptedException {
        var junction = root.resolve("junction");
        createJunction(junction, outside);

        var failure = assertThrows(FileProcessingException.class, () -> scan(junction));

        assertEquals(FileProblem.UNSUPPORTED_FILE_TYPE, failure.problem());
    }

    @Test
    @EnabledOnOs({OS.LINUX, OS.MAC})
    void symbolicLinksAreSkippedAndCounted() throws IOException {
        Files.createSymbolicLink(selected.resolve("link"), outside);
        Files.createSymbolicLink(selected.resolve("link.txt"), outside.resolve("secret.txt"));

        assertOnlyRegularFileIsFound(2);
    }

    @Test
    void numberedNameMustNotBecomeTooLong() throws IOException {
        var name = "n".repeat(EntryPath.MAXIMUM_NAME_LENGTH);
        List<Path> sameNames =
                List.of(Files.createFile(selected.resolve(name)), Files.createFile(outside.resolve(name)));

        var failure = assertThrows(
                FileProcessingException.class, () -> scanner.scan(sameNames, new CancellationToken()));

        assertEquals(FileProblem.UNSUPPORTED_NAME, failure.problem());
    }

    @Test
    void driveRootIsRejected() {
        var failure = assertThrows(FileProcessingException.class, () -> scan(root.getRoot()));

        assertEquals(FileProblem.WHOLE_DRIVE, failure.problem());
    }

    private void assertOnlyRegularFileIsFound(int skippedLinks) {
        var tree = scan(selected);

        assertEquals(skippedLinks, tree.skippedLinks());
        assertEquals(List.of("selected", "selected/a.txt"), pathsOf(tree));
    }

    private SourceTree scan(Path selection) {
        return scanner.scan(List.of(selection), new CancellationToken());
    }

    private static List<String> pathsOf(SourceTree tree) {
        return tree.manifest().entries().stream().map(entry -> entry.path().toString()).toList();
    }

    private static void createJunction(Path link, Path target) throws IOException, InterruptedException {
        var process = new ProcessBuilder("cmd", "/c", "mklink", "/J", link.toString(), target.toString())
                .redirectErrorStream(true)
                .start();
        process.getInputStream().readAllBytes();
        assertTrue(process.waitFor(10, TimeUnit.SECONDS) && process.exitValue() == 0);
    }
}
