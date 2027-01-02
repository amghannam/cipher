package com.cipher.service;

import com.cipher.container.ContainerFixtures;
import com.cipher.exception.CipherException;
import com.cipher.exception.ContainerAuthenticationException;
import com.cipher.exception.ContainerFormatException;
import com.cipher.exception.ContainerProblem;
import com.cipher.exception.FileProblem;
import com.cipher.exception.FileProcessingException;
import com.cipher.exception.IncorrectPassphraseException;
import com.cipher.exception.LeftoverContents;
import com.cipher.exception.OperationCancelledException;
import com.cipher.operation.CancellationToken;
import com.cipher.operation.LeftoverOutput;
import com.cipher.operation.OperationMonitor;
import com.cipher.operation.OperationPhase;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.io.UncheckedIOException;
import java.nio.channels.FileChannel;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledOnOs;
import org.junit.jupiter.api.condition.OS;
import org.junit.jupiter.api.function.Executable;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;


import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FailureIntegrationTest {

    private static final int SEGMENT = 1 << 20;

    @TempDir
    private Path root;
    private ServiceFixture fixture;
    private Path source;

    @BeforeEach
    void createFixture() throws IOException {
        fixture = new ServiceFixture(root);
        source = fixture.writeSource("a.txt", "x".repeat(3 * SEGMENT));
    }

    @Test
    void wrongPassphraseLeavesNoOutput() throws IOException {
        fixture.encrypt(source);

        assertThrows(IncorrectPassphraseException.class,
                () -> fixture.decrypt("wrong passphrase", ServiceFixture.monitor()));

        assertOnlyContainerRemains();
    }

    @Test
    void modificationNearEndLeavesNoOutput() throws IOException {
        fixture.encrypt(source);
        byte[] container = Files.readAllBytes(fixture.container);
        container[container.length - 1] ^= 1;
        Files.write(fixture.container, container);

        assertRejectedWithoutOutput(ContainerAuthenticationException.class);
    }

    @ParameterizedTest
    @ValueSource(longs = {88 + SEGMENT, 88 + 2 * SEGMENT, 88 + SEGMENT + 500})
    void truncatedContainerLeavesNoOutput(long length) throws IOException {
        fixture.encrypt(source);
        truncateContainer(length);

        assertRejectedWithoutOutput(CipherException.class);
    }

    @ParameterizedTest
    @ValueSource(longs = {20, 88, 100})
    void severelyTruncatedContainerIsRecognizedWithoutPassphrase(long length) throws IOException {
        fixture.encrypt(source);
        truncateContainer(length);

        assertEquals(ContainerProblem.TRUNCATED, fixture.inspect().problem().orElseThrow());
        assertThrows(ContainerFormatException.class, fixture::decrypt);
    }

    @ParameterizedTest
    @ValueSource(strings = {"../escaped.txt", "C:/escaped.txt", "..\\escaped.txt"})
    void hostileContainerWritesNothing(String path) throws IOException {
        Files.write(fixture.container, ContainerFixtures.containerWithRawEntry(1, path, 0));

        assertThrows(ContainerFormatException.class, fixture::decrypt);

        assertOnlyContainerRemains();
        assertFalse(Files.exists(root.resolve("escaped.txt")));
    }

    @ParameterizedTest
    @ValueSource(longs = {Long.MIN_VALUE, Long.MAX_VALUE, -62_135_596_800_001L})
    void extremeModificationTimeNeverPreventsControlledOutcome(long modified) throws IOException {
        Files.write(fixture.container, ContainerFixtures.containerWithPayload(payload -> {
            payload.writeInt(1);
            ContainerFixtures.writeRawEntry(payload, 1, "a", 0, modified);
        }));

        var result = fixture.decrypt();

        assertTrue(Files.exists(result.directory().resolve("a")));
    }

    @ParameterizedTest
    @EnumSource(value = OperationPhase.class, names = {"SCANNING", "DERIVING_KEY", "PROCESSING"})
    void cancelledEncryptionLeavesNoOutput(OperationPhase phase) throws IOException {
        assertThrows(OperationCancelledException.class,
                () -> fixture.encrypt(false, monitorCancelledDuring(phase), source));

        assertTrue(fixture.outputNames().isEmpty());
        assertTrue(Files.exists(source));
    }

    @ParameterizedTest
    @EnumSource(value = OperationPhase.class, names = {"DERIVING_KEY", "PROCESSING"})
    void cancelledDecryptionLeavesNoOutput(OperationPhase phase) throws IOException {
        fixture.encrypt(source);

        assertThrows(OperationCancelledException.class,
                () -> fixture.decrypt(ContainerFixtures.PASSPHRASE, monitorCancelledDuring(phase)));

        assertOnlyContainerRemains();
    }

    @Test
    @EnabledOnOs(OS.WINDOWS)
        // Other systems delete files that are in use.
    void blockedTemporaryFileIsReportedAfterCancellation() throws IOException {
        var blocked = new AtomicReference<HeldFile>();
        var cancellation = new CancellationToken();
        var monitor = new OperationMonitor(cancellation, progress -> {
            if (progress.phase() == OperationPhase.DERIVING_KEY) {
                blocked.set(HeldFile.onlyOneIn(fixture.output));
                cancellation.cancel();
            }
        });

        var failure = assertThrows(
                OperationCancelledException.class, () -> fixture.encrypt(false, monitor, source));

        try (HeldFile file = blocked.get()) {
            assertEquals(Optional.of(new LeftoverOutput(file.path(), LeftoverContents.ENCRYPTED)),
                    LeftoverOutput.of(failure));
        }
    }

    @Test
    void existingContainerIsReplacedOnlyWithApproval() throws IOException {
        Files.writeString(fixture.container, "existing");

        assertProblem(FileProblem.ALREADY_EXISTS, () -> fixture.encrypt(source));
        assertEquals("existing", Files.readString(fixture.container));

        fixture.encrypt(true, ServiceFixture.monitor(), source);
        assertEquals(1, fixture.verify().itemCount());
    }

    @Test
    void failedReplacementKeepsExistingContainer() throws IOException {
        Files.writeString(fixture.container, "existing");

        assertThrows(OperationCancelledException.class,
                () -> fixture.encrypt(true, monitorCancelledDuring(OperationPhase.PROCESSING), source));

        assertEquals("existing", Files.readString(fixture.container));
        assertOnlyContainerRemains();
    }

    @Test
    void existingExtractionDirectoryIsNeverTouched() throws IOException {
        fixture.encrypt(fixture.writeSource("b.txt", "new"));
        var existing = Files.createDirectory(fixture.output.resolve("Personal"));
        Files.writeString(existing.resolve("b.txt"), "old");

        var result = fixture.decrypt();

        assertEquals(fixture.output.resolve("Personal (2)"), result.directory());
        assertEquals(Map.of("b.txt", "old"), ServiceFixture.contentsOf(existing));
    }

    @Test
    void outputMustNotReplaceSource() throws IOException {
        Files.writeString(fixture.container, "precious");

        assertProblem(FileProblem.OUTPUT_IS_SOURCE,
                () -> fixture.encrypt(true, ServiceFixture.monitor(), fixture.output));

        assertEquals("precious", Files.readString(fixture.container));
    }

    @Test
    void outputMustNotReplaceSourceUnderAnotherPath() throws IOException {
        Files.createLink(fixture.container, source);

        assertProblem(FileProblem.OUTPUT_IS_SOURCE,
                () -> fixture.encrypt(true, ServiceFixture.monitor(), source));

        assertTrue(Files.isSameFile(source, fixture.container));
    }

    @Test
    void directoryIsNoContainer() throws IOException {
        Files.createDirectory(fixture.container);

        var failure = assertThrows(ContainerFormatException.class, fixture::inspect);

        assertEquals(ContainerProblem.NOT_A_CONTAINER, failure.problem());
    }

    @Test
    void missingItemsAreReported() throws IOException {
        assertProblem(FileProblem.NOT_FOUND, () -> fixture.encrypt(fixture.sources.resolve("missing.txt")));
        assertProblem(FileProblem.NOT_FOUND, fixture::inspect);

        assertTrue(fixture.outputNames().isEmpty());
    }

    @Test
    void fileThatChangesDuringEncryptionIsReported() throws IOException {
        var monitor = new OperationMonitor(new CancellationToken(), progress -> {
            if (progress.phase() == OperationPhase.DERIVING_KEY) {
                truncate(source, 10);
            }
        });

        assertProblem(FileProblem.CHANGED_DURING_READ, () -> fixture.encrypt(false, monitor, source));

        assertTrue(fixture.outputNames().isEmpty());
    }

    @ParameterizedTest
    @ValueSource(ints = {20, 200, 2 * SEGMENT})
    void newContainerThatIsNotStoredCorrectlyIsDiscarded(int position) throws IOException {
        Files.writeString(fixture.container, "existing");
        var derivations = new AtomicInteger();
        var monitor = new OperationMonitor(new CancellationToken(), progress -> {
            if (progress.phase() == OperationPhase.DERIVING_KEY && derivations.incrementAndGet() == 2) {
                invertByte(onlyTemporaryFile(), position);
            }
        });

        assertProblem(FileProblem.VERIFICATION_FAILED, () -> fixture.encryptVerified(monitor, source));

        assertEquals("existing", Files.readString(fixture.container));
        assertOnlyContainerRemains();
    }

    @Test
    void verificationCanBeCancelled() throws IOException {
        assertThrows(OperationCancelledException.class,
                () -> fixture.encryptVerified(monitorCancelledDuring(OperationPhase.VERIFYING), source));

        assertTrue(fixture.outputNames().isEmpty());
    }

    @Test
    void selectionThatContainerDoesNotHoldIsReported() throws IOException {
        fixture.encrypt(source);

        assertProblem(FileProblem.SELECTION_OUTDATED, () -> fixture.decryptOnly("a.txt", "missing.txt"));

        assertOnlyContainerRemains();
    }

    @Test
    void damageOutsideTheSelectionIsStillDetected() throws IOException {
        Path small = fixture.writeSource("b.txt", "b");
        fixture.encrypt(small, source);
        invertByte(fixture.container, 2 * SEGMENT);

        assertThrows(ContainerAuthenticationException.class, () -> fixture.decryptOnly("b.txt"));

        assertOnlyContainerRemains();
    }

    private Path onlyTemporaryFile() {
        try (var files = Files.list(fixture.output)) {
            return files.filter(file -> !file.equals(fixture.container)).findFirst().orElseThrow();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private void truncateContainer(long length) {
        truncate(fixture.container, length);
    }

    private void assertRejectedWithoutOutput(Class<? extends CipherException> reason) throws IOException {
        assertThrows(reason, fixture::decrypt);
        assertThrows(reason, fixture::verify);
        assertOnlyContainerRemains();
    }

    private void assertOnlyContainerRemains() throws IOException {
        assertEquals(List.of("Personal.cph"), fixture.outputNames());
    }

    private static void truncate(Path file, long length) {
        try (var channel = FileChannel.open(file, StandardOpenOption.WRITE)) {
            channel.truncate(length);
        } catch (IOException e) {
            throw new FileProcessingException(e, file);
        }
    }

    private static void invertByte(Path file, long position) {
        try (var contents = new RandomAccessFile(file.toFile(), "rw")) {
            contents.seek(position);
            int value = contents.read();
            contents.seek(position);
            contents.write(~value);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static void assertProblem(FileProblem expected, Executable operation) {
        assertEquals(expected, assertThrows(FileProcessingException.class, operation).problem());
    }

    private static OperationMonitor monitorCancelledDuring(OperationPhase phase) {
        var cancellation = new CancellationToken();
        return new OperationMonitor(cancellation, progress -> {
            if (progress.phase() == phase) {
                cancellation.cancel();
            }
        });
    }
}
