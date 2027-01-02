package com.cipher.service;

import com.cipher.container.ContainerFixtures;
import com.cipher.exception.ContainerProblem;
import com.cipher.exception.IncorrectPassphraseException;
import com.cipher.operation.CancellationToken;
import com.cipher.operation.OperationMonitor;
import com.cipher.operation.OperationPhase;
import java.io.BufferedOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;


import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RoundTripIntegrationTest {

    private static final long LARGE_FILE_BYTES = 400L << 20;
    private static final int CHUNK_BYTES = 1 << 20;

    @TempDir
    private Path root;
    private ServiceFixture fixture;

    @BeforeEach
    void createFixture() throws IOException {
        fixture = new ServiceFixture(root);
    }

    @Test
    void singleFile() throws IOException {
        Path source = fixture.writeSource("Passport.txt", "passport");

        fixture.encrypt(source);
        var result = fixture.decrypt();

        assertEquals(fixture.output.resolve("Personal"), result.directory());
        assertEquals(Map.of("Passport.txt", "passport"), ServiceFixture.contentsOf(result.directory()));
        assertEquals("passport", Files.readString(source));
    }

    @Test
    void nestedDirectoriesEmptyItemsAndUnicodeNames() throws IOException {
        fixture.writeSource("Documents/Contracts/Contract.txt", "contract");
        fixture.writeSource("Documents/empty.txt", "");
        fixture.writeSource("Documents/\u65E5\u672C\u8A9E/\u0444\u0430\u0439\u043B \uD83D\uDD12.txt", "unicode");
        Files.createDirectory(fixture.sources.resolve("Documents/Empty folder"));
        Path second = fixture.writeSource("Notes.txt", "notes");
        Map<String, String> expected = ServiceFixture.contentsOf(fixture.sources);

        EncryptionResult encrypted = fixture.encrypt(fixture.sources.resolve("Documents"), second);
        DecryptionResult decrypted = fixture.decrypt();

        assertEquals(expected, ServiceFixture.contentsOf(decrypted.directory()));
        assertEquals(expected.size(), encrypted.itemCount());
        assertEquals(encrypted.itemCount(), decrypted.itemCount());
        assertEquals(encrypted.processedBytes(), decrypted.processedBytes());
    }

    @Test
    void sameNameFromDifferentDirectoriesIsNumbered() throws IOException {
        Path first = fixture.writeSource("a/Report.txt", "first");
        Path second = fixture.writeSource("b/REPORT.txt", "second");

        fixture.encrypt(first, second);

        assertEquals(Map.of("Report.txt", "first", "REPORT (2).txt", "second"),
                ServiceFixture.contentsOf(fixture.decrypt().directory()));
    }

    @Test
    void onlyItemIsNamedUnlessThereAreSeveral() throws IOException {
        Path file = fixture.writeSource("docs/a.txt", "a");
        Path other = fixture.writeSource("b.txt", "b");

        fixture.encrypt(file.getParent());
        var single = fixture.decrypt();
        fixture.encrypt(true, ServiceFixture.monitor(), file, other);
        var several = fixture.decrypt();

        assertEquals(Optional.of(single.directory().resolve("docs")), single.onlyItem());
        assertEquals(Optional.empty(), several.onlyItem());
    }

    @Test
    void modificationTimesAreRestored() throws IOException {
        var time = FileTime.fromMillis(1_500_000_000_000L);
        Path file = fixture.writeSource("docs/a.txt", "a");
        Files.setLastModifiedTime(file, time);
        Files.setLastModifiedTime(file.getParent(), time);

        fixture.encrypt(file.getParent());
        var restored = fixture.decrypt().directory().resolve("docs");

        assertEquals(time, Files.getLastModifiedTime(restored));
        assertEquals(time, Files.getLastModifiedTime(restored.resolve("a.txt")));
    }

    @Test
    void containerCanBeCreatedInsideSelectedDirectory() throws IOException {
        Files.writeString(fixture.output.resolve("a.txt"), "a");

        fixture.encrypt(fixture.output);

        assertEquals(Map.of("output", "<directory>", "output/a.txt", "a"),
                ServiceFixture.contentsOf(fixture.decrypt().directory()));
    }

    @Test
    void containerCanBeEncryptedAgain() throws IOException {
        fixture.encrypt(fixture.writeSource("a.txt", "abc"));
        Path inner = Files.move(fixture.container, fixture.sources.resolve("inner.cph"));

        fixture.encrypt(inner);
        var restored = fixture.decrypt().directory().resolve("inner.cph");

        assertEquals(-1, Files.mismatch(inner, restored));
    }

    @ParameterizedTest
    @ValueSource(strings = {"'; DROP TABLE users; --", "${jndi:ldap://x/a}", "%s%n%x%d%s%n%x%d",
            "../../../../etc/passwd", "<script>alert(1)</script>",
            "& del /q C:\\* & ||", "$(whoami) `id`", "{} {} \"quoted\" \\",
            "\u202Ereversed text", "\uD83D\uDE00 \u0436\u0639\u4E2D \u00FC\u00DF abcd"})
    void specialCharactersInPassphraseAreOrdinaryText(String passphrase) throws IOException {
        fixture.encryptWith(passphrase, fixture.writeSource("a.txt", "abc"));

        var result = fixture.decrypt(passphrase, ServiceFixture.monitor());

        assertEquals(Map.of("a.txt", "abc"), ServiceFixture.contentsOf(result.directory()));
        assertThrows(IncorrectPassphraseException.class,
                () -> fixture.decrypt(passphrase + " ", ServiceFixture.monitor()));
    }

    @Test
    void verificationAndInspectionWriteNothing() throws IOException {
        fixture.encrypt(fixture.writeSource("a.txt", "abc"));

        VerificationResult verification = fixture.verify();
        var inspection = fixture.inspect();

        assertEquals(1, verification.itemCount());
        assertEquals(3, verification.processedBytes());
        assertEquals(Optional.<ContainerProblem>empty(), inspection.problem());
        assertTrue(inspection.header().isPresent());
        assertEquals(1, fixture.outputNames().size());
    }

    @Test
    void newContainerIsVerifiedFromDriveOnRequest() throws IOException {
        var phases = EnumSet.noneOf(OperationPhase.class);
        var monitor = new OperationMonitor(new CancellationToken(), progress -> phases.add(progress.phase()));

        EncryptionResult result = fixture.encryptVerified(monitor, fixture.writeSource("a.txt", "abc"));

        assertTrue(result.verified());
        assertTrue(phases.contains(OperationPhase.VERIFYING));
        assertEquals(Map.of("a.txt", "abc"), ServiceFixture.contentsOf(fixture.decrypt().directory()));
    }

    @Test
    void verifiedContainerCanBeReplaced() throws IOException {
        fixture.encryptVerified(ServiceFixture.monitor(), fixture.writeSource("a.txt", "abc"));

        fixture.encryptVerified(ServiceFixture.monitor(), fixture.writeSource("b.txt", "new"));

        assertEquals(Map.of("b.txt", "new"), ServiceFixture.contentsOf(fixture.decrypt().directory()));
    }

    @Test
    void onlySelectedItemsAreRestored() throws IOException {
        fixture.writeSource("docs/a.txt", "a");
        fixture.writeSource("docs/b.txt", "b");
        fixture.writeSource("docs/deep/c.txt", "c");
        fixture.writeSource("docs/deep/er/d.txt", "d");
        fixture.encrypt(fixture.sources.resolve("docs"), fixture.writeSource("e.txt", "e"));

        var result = fixture.decryptOnly("docs/b.txt", "docs/deep");

        assertEquals(Map.of("docs", "<directory>", "docs/b.txt", "b", "docs/deep", "<directory>",
                        "docs/deep/c.txt", "c", "docs/deep/er", "<directory>", "docs/deep/er/d.txt", "d"),
                ServiceFixture.contentsOf(result.directory()));
        assertEquals(6, result.itemCount());
        assertEquals(3, result.processedBytes());
    }

    @Test
    void contentsCanBeListedWithoutRestoring() throws IOException {
        fixture.encrypt(fixture.writeSource("docs/a.txt", "abc").getParent());

        var contents = fixture.listContents(ContainerFixtures.PASSPHRASE);

        assertEquals(List.of("docs", "docs/a.txt"),
                contents.entries().stream().map(entry -> entry.path().toString()).toList());
        assertThrows(IncorrectPassphraseException.class, () -> fixture.listContents("wrong passphrase"));
        assertEquals(1, fixture.outputNames().size());
    }

    /**
     * The build limits test memory to less than the size of this file.
     */
    @Test
    void fileLargerThanMemoryIsProcessed() throws IOException {
        assertTrue(Runtime.getRuntime().maxMemory() < LARGE_FILE_BYTES);
        var source = fixture.sources.resolve("large.bin");
        writeRandomFile(source);

        fixture.encrypt(source);
        var restored = fixture.decrypt().directory().resolve("large.bin");

        assertEquals(-1, Files.mismatch(source, restored));
        assertFalse(Files.isSameFile(source, restored));
    }

    private static void writeRandomFile(Path file) throws IOException {
        var random = new Random(1);
        var chunk = new byte[CHUNK_BYTES];
        try (var output = new BufferedOutputStream(Files.newOutputStream(file))) {
            for (long written = 0; written < LARGE_FILE_BYTES; written += CHUNK_BYTES) {
                random.nextBytes(chunk);
                output.write(chunk);
            }
        }
    }
}
