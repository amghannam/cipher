package com.cipher.service;

import com.cipher.container.ContainerEngine;
import com.cipher.crypto.KeyDerivationPolicy;
import com.cipher.crypto.Passphrase;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Opens containers that were written by earlier releases. The sample files must never be regenerated.
 */
class FormatCompatibilityTest {

    @Test
    void versionOneContainerRemainsReadable(@TempDir Path directory) throws IOException {
        Path container = directory.resolve("sample-v1.cph");
        try (InputStream sample = getClass().getResourceAsStream("/containers/sample-v1.cph")) {
            Files.copy(sample, container);
        }

        ContainerEngine engine = new ContainerEngine(KeyDerivationPolicy.standard());
        try (Passphrase passphrase = Passphrase.copyOf("compatibility sample")) {
            DecryptionRequest request = new DecryptionRequest(container, directory, passphrase);
            Path restored = new DecryptionService(engine).decrypt(request, ServiceFixture.monitor()).directory();

            Map<String, String> expected = Map.of(
                    "Documents", "<directory>",
                    "Documents/\u00DCbersicht.txt", "CIPHER format version 1\n");
            assertEquals(expected, ServiceFixture.contentsOf(restored));
        }
    }
}
