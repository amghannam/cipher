package com.cipher.container;

import com.cipher.crypto.ContainerKeys;
import com.cipher.crypto.KeyDerivationPolicy;
import com.cipher.crypto.KeyDeriver;
import com.cipher.crypto.Passphrase;
import com.cipher.crypto.PayloadCipher;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * Builds containers for tests, including authentic containers with contents that CIPHER itself would never write.
 */
public final class ContainerFixtures {

    /**
     * A policy that keeps tests fast. Production code uses {@link KeyDerivationPolicy#standard()}.
     */
    public static final KeyDerivationPolicy FAST_POLICY = new KeyDerivationPolicy(10, 20, 1_000);

    /**
     * The passphrase of every fixture.
     */
    public static final String PASSPHRASE = "correct horse battery staple";

    private static final ContainerHeaderCodec HEADER_CODEC = new ContainerHeaderCodec(FAST_POLICY);

    private ContainerFixtures() {
        // Prevents instantiation because all builders are static.
    }

    /**
     * Writes the payload of a handcrafted container.
     */
    @FunctionalInterface
    public interface PayloadAuthor {

        void write(DataOutputStream payload) throws IOException;
    }

    public static byte[] containerWithPayload(PayloadAuthor author) throws IOException {
        byte[] salt = new byte[ContainerHeaderCodec.SALT_LENGTH_BYTES];
        int iterations = FAST_POLICY.preferredIterations();
        try (Passphrase passphrase = Passphrase.copyOf(PASSPHRASE);
             ContainerKeys keys = new KeyDeriver().derive(passphrase, salt, iterations)) {
            byte[] header = HEADER_CODEC.encode(new ContainerHeader(iterations, salt, keys.commitment()));
            ByteArrayOutputStream container = new ByteArrayOutputStream();
            container.write(header);
            try (OutputStream encrypted = new PayloadCipher(keys).encryptTo(container, header)) {
                author.write(new DataOutputStream(encrypted));
            }

            return container.toByteArray();
        }
    }

    public static byte[] containerWithRawEntry(int type, String path, long size) throws IOException {
        return containerWithPayload(payload -> {
            payload.writeInt(1);
            writeRawEntry(payload, type, path, size);
            payload.write(new byte[Math.clamp(size, 0, 1_000)]);
        });
    }

    public static void writeRawEntry(DataOutputStream payload, int type, String path, long size) throws IOException {
        writeRawEntry(payload, type, path, size, 0);
    }

    public static void writeRawEntry(DataOutputStream payload, int type, String path, long size, long modified)
            throws IOException {
        byte[] encodedPath = path.getBytes(StandardCharsets.UTF_8);
        payload.writeByte(type);
        payload.writeLong(modified);
        payload.writeLong(size);
        payload.writeShort(encodedPath.length);
        payload.write(encodedPath);
    }

    static byte[] containerWithSingleFile(String name, byte[] contents) throws IOException {
        Manifest manifest = new Manifest(List.of(file(name, contents.length)));
        ByteArrayOutputStream container = new ByteArrayOutputStream();
        try (Passphrase passphrase = Passphrase.copyOf(PASSPHRASE)) {
            ContainerWriter writer = new ContainerEngine(FAST_POLICY).create(container, passphrase, manifest);
            writer.contents().write(contents);
            writer.finish();
        }

        return container.toByteArray();
    }

    static ContainerReader open(byte[] container, String passphraseText) throws IOException {
        ContainerEngine engine = new ContainerEngine(FAST_POLICY);
        ByteArrayInputStream input = new ByteArrayInputStream(container);
        try (Passphrase passphrase = Passphrase.copyOf(passphraseText)) {
            ContainerHeader header = engine.readHeader(input, container.length);
            return engine.open(header, passphrase, EncryptedPayload.following(input, container.length));
        }
    }

    static ManifestEntry file(String path, long size) {
        return new ManifestEntry(EntryType.FILE, EntryPath.parse(path), size, 0);
    }

    static ManifestEntry directory(String path) {
        return new ManifestEntry(EntryType.DIRECTORY, EntryPath.parse(path), 0, 0);
    }
}
