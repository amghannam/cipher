package com.cipher.service;

import com.cipher.container.ContainerEngine;
import com.cipher.container.ContainerFixtures;
import com.cipher.container.EntryPath;
import com.cipher.container.Manifest;
import com.cipher.crypto.Passphrase;
import com.cipher.operation.CancellationToken;
import com.cipher.operation.OperationMonitor;
import com.cipher.service.EncryptionRequest.Options;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Stream;

/**
 * Runs the services against a temporary directory with a source and a destination area.
 */
final class ServiceFixture {

    private static final ContainerEngine ENGINE = new ContainerEngine(ContainerFixtures.FAST_POLICY);

    final Path sources;
    final Path output;
    final Path container;

    ServiceFixture(Path root) throws IOException {
        sources = Files.createDirectory(root.resolve("sources"));
        output = Files.createDirectory(root.resolve("output"));
        container = output.resolve("Personal.cph");
    }

    static OperationMonitor monitor() {
        return new OperationMonitor(new CancellationToken(), _ -> {
        });
    }

    Path writeSource(String name, String contents) throws IOException {
        var file = sources.resolve(name);
        Files.createDirectories(file.getParent());
        return Files.writeString(file, contents);
    }

    EncryptionResult encrypt(Path... selection) {
        return encrypt(false, monitor(), selection);
    }

    EncryptionResult encrypt(boolean replaceExisting, OperationMonitor monitor, Path... selection) {
        try (var passphrase = Passphrase.copyOf(ContainerFixtures.PASSPHRASE)) {
            return encrypt(List.of(selection), passphrase, new Options(replaceExisting, false), monitor);
        }
    }

    EncryptionResult encryptVerified(OperationMonitor monitor, Path... selection) {
        try (var passphrase = Passphrase.copyOf(ContainerFixtures.PASSPHRASE)) {
            return encrypt(List.of(selection), passphrase, new Options(true, true), monitor);
        }
    }

    EncryptionResult encryptWith(String passphraseText, Path... selection) {
        try (var passphrase = Passphrase.copyOf(passphraseText)) {
            return encrypt(List.of(selection), passphrase, new Options(false, false), monitor());
        }
    }

    DecryptionResult decrypt() {
        return decrypt(ContainerFixtures.PASSPHRASE, monitor());
    }

    DecryptionResult decrypt(String passphraseText, OperationMonitor monitor) {
        try (var passphrase = Passphrase.copyOf(passphraseText)) {
            return decrypt(passphrase, ContentSelection.everything(), monitor);
        }
    }

    DecryptionResult decryptOnly(String... paths) {
        try (var passphrase = Passphrase.copyOf(ContainerFixtures.PASSPHRASE)) {
            var selection = ContentSelection.of(Stream.of(paths).map(EntryPath::parse).toList());
            return decrypt(passphrase, selection, monitor());
        }
    }

    Manifest listContents(String passphraseText) {
        try (var passphrase = Passphrase.copyOf(passphraseText)) {
            return new InspectionService(ENGINE).listContents(container, passphrase);
        }
    }

    VerificationResult verify() {
        try (var passphrase = Passphrase.copyOf(ContainerFixtures.PASSPHRASE)) {
            return new InspectionService(ENGINE).verify(container, passphrase, monitor());
        }
    }

    ContainerInspection inspect() {
        return new InspectionService(ENGINE).inspect(container);
    }

    private EncryptionResult encrypt(
            List<Path> selection, Passphrase passphrase, Options options, OperationMonitor monitor) {
        return new EncryptionService(ENGINE, new SourceScanner())
                .encrypt(new EncryptionRequest(selection, container, passphrase, options), monitor);
    }

    private DecryptionResult decrypt(Passphrase passphrase, ContentSelection selection, OperationMonitor monitor) {
        return new DecryptionService(ENGINE)
                .decrypt(new DecryptionRequest(container, output, passphrase, selection), monitor);
    }

    /**
     * Lists the names in the output area, which exposes leftover temporary files.
     */
    List<String> outputNames() throws IOException {
        try (var files = Files.list(output)) {
            return files.map(file -> file.getFileName().toString()).sorted().toList();
        }
    }

    /**
     * Maps every relative path below a directory to its contents, or to a marker for directories.
     */
    static Map<String, String> contentsOf(Path directory) throws IOException {
        var contents = new TreeMap<String, String>();
        try (var files = Files.walk(directory)) {
            for (Path file : files.filter(path -> !path.equals(directory)).toList()) {
                var name = directory.relativize(file).toString().replace('\\', '/');
                contents.put(name, Files.isDirectory(file) ? "<directory>" : Files.readString(file));
            }
        }

        return contents;
    }
}
