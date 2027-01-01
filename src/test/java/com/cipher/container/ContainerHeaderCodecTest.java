package com.cipher.container;

import com.cipher.exception.ContainerFormatException;
import com.cipher.exception.ContainerProblem;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.zip.CRC32;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;


import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ContainerHeaderCodecTest {

    private static final int CHECKSUM_OFFSET = 84;

    private final ContainerHeaderCodec codec = new ContainerHeaderCodec(ContainerFixtures.FAST_POLICY);
    private final ContainerHeader header = new ContainerHeader(20, filled(0xAA), filled(0xBB));

    @Test
    void encodingMatchesDocumentedLayout() {
        String expectedFields = "894350480d0a1a0a" + "0001" + "0058" + "0001" + "0001" + "00000014"
                + "aa".repeat(32) + "bb".repeat(32);

        byte[] encoded = codec.encode(header);

        assertEquals(88, encoded.length);
        assertEquals(expectedFields, HexFormat.of().formatHex(encoded, 0, CHECKSUM_OFFSET));
        assertArrayEquals(withValidChecksum(encoded), encoded);
    }

    @Test
    void decodingRestoresAllFields() throws IOException {
        ContainerHeader decoded = read(codec.encode(header));

        assertEquals(1, decoded.version());
        assertEquals(20, decoded.iterations());
        assertArrayEquals(filled(0xAA), decoded.salt());
        assertArrayEquals(filled(0xBB), decoded.keyCommitment());
    }

    @Test
    void everySingleBitChangeIsRejected() {
        for (int bit = 0; bit < 88 * Byte.SIZE; bit++) {
            byte[] modified = codec.encode(header);
            modified[bit / Byte.SIZE] ^= (byte) (1 << (bit % Byte.SIZE));

            assertThrows(ContainerFormatException.class, () -> read(modified));
        }
    }

    @ParameterizedTest
    @CsvSource({
            "9, 2, UNSUPPORTED_VERSION",
            "11, 89, MALFORMED",
            "13, 9, UNSUPPORTED_ALGORITHM",
            "15, 9, UNSUPPORTED_ALGORITHM",
            "19, 1, UNSUPPORTED_ALGORITHM",
            "16, 127, UNSUPPORTED_ALGORITHM",
            "16, 255, UNSUPPORTED_ALGORITHM"
    })
    void unsupportedValuesAreRejectedEvenWithValidChecksum(int offset, int value, ContainerProblem expected) {
        byte[] modified = codec.encode(header);
        modified[offset] = (byte) value;

        assertProblem(expected, withValidChecksum(modified));
    }

    @ParameterizedTest
    @CsvSource({"0, NOT_A_CONTAINER", "7, NOT_A_CONTAINER", "8, TRUNCATED", "12, TRUNCATED", "87, TRUNCATED"})
    void shortenedHeadersAreRejected(int length, ContainerProblem expected) {
        assertProblem(expected, Arrays.copyOf(codec.encode(header), length));
    }

    private void assertProblem(ContainerProblem expected, byte[] encoded) {
        ContainerFormatException failure = assertThrows(ContainerFormatException.class, () -> read(encoded));
        assertEquals(expected, failure.problem());
    }

    private ContainerHeader read(byte[] encoded) throws IOException {
        return codec.read(new ByteArrayInputStream(encoded));
    }

    private static byte[] withValidChecksum(byte[] encoded) {
        CRC32 checksum = new CRC32();
        checksum.update(encoded, 0, CHECKSUM_OFFSET);
        byte[] result = encoded.clone();
        ByteBuffer.wrap(result).putInt(CHECKSUM_OFFSET, (int) checksum.getValue());
        return result;
    }

    private static byte[] filled(int value) {
        byte[] bytes = new byte[32];
        Arrays.fill(bytes, (byte) value);
        return bytes;
    }
}
