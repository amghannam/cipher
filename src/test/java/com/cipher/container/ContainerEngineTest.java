package com.cipher.container;

import com.cipher.crypto.Passphrase;
import com.cipher.exception.CipherException;
import com.cipher.exception.ContainerAuthenticationException;
import com.cipher.exception.ContainerFormatException;
import com.cipher.exception.ContainerProblem;
import com.cipher.exception.IncorrectPassphraseException;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import java.util.zip.CRC32;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;


import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ContainerEngineTest {

    private static final byte[] CONTENTS = "private contents".getBytes(StandardCharsets.UTF_8);

    @Test
    void roundTripRestoresManifestAndContents() throws IOException {
        byte[] container = ContainerFixtures.containerWithSingleFile("note.txt", CONTENTS);

        ContainerReader reader = ContainerFixtures.open(container, ContainerFixtures.PASSPHRASE);

        assertEquals("note.txt", reader.manifest().entries().getFirst().path().toString());
        assertArrayEquals(CONTENTS, reader.contents().readNBytes(CONTENTS.length));
        reader.verifyEnd();
    }

    @Test
    void containerRevealsNeitherNamesNorContents() throws IOException {
        byte[] container = ContainerFixtures.containerWithSingleFile("note.txt", CONTENTS);

        String visible = new String(container, StandardCharsets.ISO_8859_1);

        assertFalse(visible.contains("note.txt"));
        assertFalse(visible.contains("private"));
    }

    @Test
    void predictedLengthMatchesActualLength() throws IOException {
        byte[] container = ContainerFixtures.containerWithSingleFile("note.txt", CONTENTS);
        Manifest manifest = new Manifest(List.of(ContainerFixtures.file("note.txt", CONTENTS.length)));

        assertEquals(container.length, ContainerEngine.containerLength(manifest));
    }

    @Test
    void wrongPassphraseIsDistinguishedFromDamage() throws IOException {
        byte[] container = ContainerFixtures.containerWithSingleFile("note.txt", CONTENTS);

        assertThrows(IncorrectPassphraseException.class, () -> ContainerFixtures.open(container, "wrong passphrase"));
    }

    @Test
    void everyContainerHasItsOwnSalt() throws IOException {
        byte[] first = ContainerFixtures.containerWithSingleFile("note.txt", CONTENTS);
        byte[] second = ContainerFixtures.containerWithSingleFile("note.txt", CONTENTS);

        assertFalse(Arrays.equals(first, 20, 52, second, 20, 52));
    }

    /**
     * Recomputes the checksum after each change, as an attacker would, so that only cryptography can object.
     */
    @Test
    void everyForgedHeaderByteIsRejected() throws IOException {
        byte[] container = ContainerFixtures.containerWithSingleFile("note.txt", CONTENTS);

        for (int offset = 0; offset < 84; offset++) {
            byte[] forged = container.clone();
            forged[offset] ^= 1;
            CRC32 checksum = new CRC32();
            checksum.update(forged, 0, 84);
            ByteBuffer.wrap(forged).putInt(84, (int) checksum.getValue());

            assertThrows(CipherException.class, () -> ContainerFixtures.open(forged, ContainerFixtures.PASSPHRASE));
        }
    }

    @Test
    void modifiedPayloadIsRejected() throws IOException {
        byte[] container = ContainerFixtures.containerWithSingleFile("note.txt", CONTENTS);
        container[container.length - 20] ^= 1;

        assertThrows(ContainerAuthenticationException.class,
                () -> ContainerFixtures.open(container, ContainerFixtures.PASSPHRASE));
    }

    @Test
    void abandonedWriterLeavesRejectedContainer() throws IOException {
        Manifest manifest = new Manifest(List.of(ContainerFixtures.file("note.txt", CONTENTS.length)));
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        try (Passphrase passphrase = Passphrase.copyOf(ContainerFixtures.PASSPHRASE)) {
            ContainerEngine engine = new ContainerEngine(ContainerFixtures.FAST_POLICY);
            engine.create(output, passphrase, manifest).contents().write(CONTENTS);
        }

        assertThrows(ContainerFormatException.class,
                () -> ContainerFixtures.open(output.toByteArray(), ContainerFixtures.PASSPHRASE));
    }

    @ParameterizedTest
    @ValueSource(strings = {"../evil.txt", "a/../../evil.txt", "/evil.txt", "C:/evil.txt", "..\\evil.txt", "NUL",
            "file.txt:stream", ""})
    void authenticContainerWithUnsafePathIsRejected(String path) throws IOException {
        assertMalformed(ContainerFixtures.containerWithRawEntry(1, path, 0));
    }

    @ParameterizedTest
    @CsvSource({"3, a, 0", "0, a, 0", "1, a, -1", "2, a, 5"})
    void authenticContainerWithInvalidEntryIsRejected(int type, String path, long size) throws IOException {
        assertMalformed(ContainerFixtures.containerWithRawEntry(type, path, size));
    }

    @ParameterizedTest
    @ValueSource(ints = {-1, Integer.MAX_VALUE, ManifestCodec.MAXIMUM_ENTRIES + 1, ManifestCodec.MAXIMUM_ENTRIES, 1})
    void excessiveEntryCountIsRejected(int count) throws IOException {
        assertMalformed(ContainerFixtures.containerWithPayload(payload -> payload.writeInt(count)));
    }

    @Test
    void contentsShorterThanDeclaredAreReportedAsTruncated() throws IOException {
        assertProblem(ContainerProblem.TRUNCATED, ContainerFixtures.containerWithRawEntry(1, "a", 1_000_000));
    }

    @Test
    void dataAfterLastFileIsRejected() throws IOException {
        assertMalformed(ContainerFixtures.containerWithPayload(payload -> {
            payload.writeInt(0);
            payload.write(1);
        }));
    }

    @Test
    void duplicatePathsAreRejected() throws IOException {
        assertMalformed(ContainerFixtures.containerWithPayload(payload -> {
            payload.writeInt(2);
            ContainerFixtures.writeRawEntry(payload, 1, "a", 0);
            ContainerFixtures.writeRawEntry(payload, 1, "A", 0);
        }));
    }

    private static void assertMalformed(byte[] container) {
        assertProblem(ContainerProblem.MALFORMED, container);
    }

    private static void assertProblem(ContainerProblem expected, byte[] container) {
        ContainerFormatException failure = assertThrows(ContainerFormatException.class,
                () -> ContainerFixtures.open(container, ContainerFixtures.PASSPHRASE));
        assertEquals(expected, failure.problem());
    }
}
