package com.cipher.container;

import com.cipher.exception.ContainerFormatException;
import com.cipher.exception.ContainerProblem;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.EOFException;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * Converts manifests to and from their binary form.
 *
 * <p>Declared counts and lengths are checked against fixed limits before memory is allocated for them, because a
 * container from another person can be authentic and still hostile.
 */
public final class ManifestCodec {

    /**
     * The largest number of entries in one container.
     */
    public static final int MAXIMUM_ENTRIES = 1_000_000;

    /**
     * The largest encoded manifest in bytes.
     */
    public static final long MAXIMUM_LENGTH_BYTES = 128L << 20;

    private static final int FIXED_ENTRY_LENGTH_BYTES = Byte.BYTES + 2 * Long.BYTES + Short.BYTES;

    private ManifestCodec() {
        // Prevents instantiation because all operations are stateless.
    }

    /**
     * Returns whether a manifest stays within the limits that readers enforce.
     *
     * @param manifest the manifest
     * @return {@code true} if the manifest can be stored in a container
     */
    public static boolean isWithinLimits(Manifest manifest) {
        return manifest.entries().size() <= MAXIMUM_ENTRIES && encodedLength(manifest) <= MAXIMUM_LENGTH_BYTES;
    }

    /**
     * Calculates the length of the binary form of a manifest.
     *
     * @param manifest the manifest
     * @return the encoded length in bytes
     */
    public static long encodedLength(Manifest manifest) {
        return manifest.entries().stream().mapToLong(ManifestCodec::encodedLength).sum() + Integer.BYTES;
    }

    /**
     * Writes a manifest.
     *
     * @param manifest the manifest
     * @param output   the destination
     * @throws IOException if the destination fails
     */
    static void write(Manifest manifest, DataOutputStream output) throws IOException {
        output.writeInt(manifest.entries().size());
        for (ManifestEntry entry : manifest.entries()) {
            byte[] path = entry.path().toString().getBytes(StandardCharsets.UTF_8);
            output.writeByte(entry.type().identifier());
            output.writeLong(entry.lastModifiedMillis());
            output.writeLong(entry.size());
            output.writeShort(path.length);
            output.write(path);
        }
    }

    /**
     * Reads and validates a manifest.
     *
     * @param input the source
     * @return the manifest
     * @throws ContainerFormatException if the manifest is malformed or exceeds a limit
     * @throws IOException              if the source fails
     */
    static Manifest read(DataInputStream input) throws IOException {
        try {
            return new Manifest(readEntries(input));
        } catch (IllegalArgumentException | EOFException | CharacterCodingException _) {
            throw new ContainerFormatException(ContainerProblem.MALFORMED);
        }
    }

    private static List<ManifestEntry> readEntries(DataInputStream input) throws IOException {
        int count = input.readInt();
        requireWithinLimit(Integer.toUnsignedLong(count), MAXIMUM_ENTRIES);

        List<ManifestEntry> entries = new ArrayList<>();
        long consumed = Integer.BYTES;
        for (int i = 0; i < count; i++) {
            ManifestEntry entry = readEntry(input);
            consumed += encodedLength(entry);
            requireWithinLimit(consumed, MAXIMUM_LENGTH_BYTES);
            entries.add(entry);
        }

        return entries;
    }

    private static ManifestEntry readEntry(DataInputStream input) throws IOException {
        EntryType type = EntryType.fromIdentifier(input.readUnsignedByte());
        long lastModifiedMillis = input.readLong();
        long size = input.readLong();
        int pathLength = input.readUnsignedShort();
        requireWithinLimit(pathLength, EntryPath.MAXIMUM_LENGTH_BYTES);

        byte[] encodedPath = new byte[pathLength];
        input.readFully(encodedPath);
        String path = StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(encodedPath)).toString();
        return new ManifestEntry(type, EntryPath.parse(path), size, lastModifiedMillis);
    }

    private static long encodedLength(ManifestEntry entry) {
        return FIXED_ENTRY_LENGTH_BYTES + entry.path().toString().getBytes(StandardCharsets.UTF_8).length;
    }

    private static void requireWithinLimit(long value, long limit) {
        if (value > limit) {
            throw new ContainerFormatException(ContainerProblem.MALFORMED);
        }
    }
}
