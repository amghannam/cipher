package com.cipher.service;

import com.cipher.container.ContainerEngine;
import com.cipher.container.ContainerWriter;
import com.cipher.container.Manifest;
import com.cipher.exception.CipherException;
import com.cipher.exception.FileProblem;
import com.cipher.exception.FileProcessingException;
import com.cipher.operation.OperationMonitor;
import com.cipher.operation.OperationPhase;
import com.cipher.service.ContentCopier.Endpoint;
import com.cipher.service.SourceTree.SourceFile;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Packages files and directories into an encrypted container.
 *
 * <p>Source files are only ever read. The container appears at its destination only after it is complete.
 */
public final class EncryptionService {

    private final ContainerEngine engine;
    private final SourceScanner scanner;

    /**
     * Creates the service.
     *
     * @param engine  the container engine
     * @param scanner the scanner for selected items
     */
    public EncryptionService(ContainerEngine engine, SourceScanner scanner) {
        this.engine = engine;
        this.scanner = scanner;
    }

    /**
     * Encrypts a selection.
     *
     * @param request the selection, destination, and passphrase
     * @param monitor the receiver of progress and source of cancellation requests
     * @return the result
     * @throws CipherException if the operation fails or is cancelled, in which case no output remains
     */
    public EncryptionResult encrypt(EncryptionRequest request, OperationMonitor monitor) {
        monitor.enterPhase(OperationPhase.SCANNING);
        SourceTree tree = scanner.scan(request.sources(), monitor.cancellation());
        requireSeparateOutput(tree, request.output());

        // The scan comes first because the output may be located inside a selected directory.
        try (PendingFile pending = PendingFile.create(request.output(), request.replaceExisting())) {
            Manifest manifest = tree.manifest();
            DiskSpace.require(request.output().getParent(), ContainerEngine.containerLength(manifest));
            writeContainer(request, tree, new Output(pending, monitor));
            monitor.enterPhase(OperationPhase.FINALIZING);
            pending.commit();
            return new EncryptionResult(
                    request.output(), manifest.entries().size(), manifest.totalSize(), tree.skippedLinks());
        }
    }

    private void writeContainer(EncryptionRequest request, SourceTree tree, Output output) {
        output.monitor().enterPhase(OperationPhase.DERIVING_KEY);
        try {
            ContainerWriter writer =
                    engine.create(output.file().stream(), request.passphrase(), tree.manifest());
            output.monitor().startProcessing(tree.manifest().totalSize());
            ContentCopier copier = new ContentCopier(output.monitor());
            for (SourceFile file : tree.files()) {
                copyFile(file, new Endpoint<>(writer.contents(), request.output()), copier);
            }

            writer.finish();
        } catch (IOException e) {
            throw DiskSpace.explainWriteFailure(e, request.output());
        }
    }

    private static void copyFile(SourceFile file, Endpoint<OutputStream> target, ContentCopier copier) {
        try (InputStream input = Files.newInputStream(file.path())) {
            boolean complete = copier.copy(new Endpoint<>(input, file.path()), target, file.entry().size());
            boolean touched = lastModifiedMillis(file.path()) != file.entry().lastModifiedMillis();

            if (!complete || touched || input.read() >= 0) {
                throw new FileProcessingException(FileProblem.CHANGED_DURING_READ, file.path());
            }
        } catch (IOException e) {
            throw new FileProcessingException(e, file.path());
        }
    }

    private static long lastModifiedMillis(Path file) throws IOException {
        return Files.getLastModifiedTime(file).toMillis();
    }

    private static void requireSeparateOutput(SourceTree tree, Path output) {
        if (tree.files().stream().anyMatch(file -> file.path().equals(output))) {
            throw new FileProcessingException(FileProblem.OUTPUT_IS_SOURCE, output);
        }
    }

    private record Output(PendingFile file, OperationMonitor monitor) {
    }
}
