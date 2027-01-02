package com.cipher.service;

import com.cipher.container.ContainerEngine;
import com.cipher.container.Manifest;
import com.cipher.exception.CipherException;
import com.cipher.exception.ContainerFormatException;
import com.cipher.exception.ContainerProblem;
import com.cipher.exception.FileProblem;
import com.cipher.exception.FileProcessingException;
import com.cipher.exception.LeftoverOutputException;
import com.cipher.exception.OperationCancelledException;
import com.cipher.operation.OperationMonitor;
import com.cipher.operation.OperationPhase;
import com.cipher.service.ContentCopier.Endpoint;
import com.cipher.service.SourceTree.SourceFile;
import java.io.IOException;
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
     * @throws CipherException if the operation fails or is cancelled. Temporary output is then deleted. If that is not
     *                         possible, a suppressed {@link LeftoverOutputException} reports what remains
     */
    public EncryptionResult encrypt(EncryptionRequest request, OperationMonitor monitor) {
        monitor.enterPhase(OperationPhase.SCANNING);
        var tree = scanner.scan(request.sources(), monitor.cancellation());
        requireSeparateOutput(tree, request.output());

        // The scan comes first because the output may be located inside a selected directory.
        try (var pending = PendingFile.create(request.output(), request.options().replaceExisting())) {
            var manifest = tree.manifest();
            requireRoom(request.output().getParent(), ContainerEngine.containerLength(manifest));
            var output = new Output(pending, monitor);
            writeContainer(request, tree, output);
            if (request.options().verify()) {
                requireIntact(request, manifest, output);
            }

            monitor.enterPhase(OperationPhase.FINALIZING);
            pending.commit();
            return new EncryptionResult(request.output(), manifest.entries().size(), manifest.totalSize(),
                    tree.skippedLinks(), request.options().verify());
        }
    }

    /**
     * Returns whether an encryption needs the approval of the user because it would replace a file. Anything else with
     * the name of the output, such as a directory, is never replaced and causes a failure.
     *
     * @param output the path of the new container
     * @return {@code true} if the output is an existing file
     */
    public boolean wouldReplace(Path output) {
        return PendingFile.isReplaceable(output);
    }

    private void writeContainer(EncryptionRequest request, SourceTree tree, Output output) {
        output.monitor().enterPhase(OperationPhase.DERIVING_KEY);
        try {
            var writer = engine.create(output.file().stream(), request.passphrase(), tree.manifest());
            output.monitor().enterPhase(OperationPhase.PROCESSING, tree.manifest().totalSize());
            var copier = new ContentCopier(output.monitor());
            for (SourceFile file : tree.files()) {
                copyFile(file, new Endpoint<>(writer.contents(), request.output()), copier);
            }

            writer.finish();
            output.monitor().enterPhase(OperationPhase.FINALIZING);
            output.file().complete();
        } catch (IOException e) {
            throw DiskSpace.explainWriteFailure(e, request.output());
        }
    }

    /**
     * Reads the new container back while it still has its temporary name. An existing container is therefore replaced
     * only by one that is known to be intact.
     */
    private void requireIntact(EncryptionRequest request, Manifest expected, Output output) {
        Path written = output.file().location();
        FileCache.discard(written);
        try (var container = ContainerFile.open(engine, written)) {
            var stored = container.authenticate(request.passphrase(), output.monitor(), OperationPhase.VERIFYING);
            if (!stored.entries().equals(expected.entries())) {
                throw new ContainerFormatException(ContainerProblem.MALFORMED);
            }
        } catch (OperationCancelledException e) {
            throw e;
        } catch (CipherException e) {
            throw new FileProcessingException(FileProblem.VERIFICATION_FAILED, request.output(), e);
        }
    }

    private static void requireRoom(Path directory, long containerBytes) {
        FileSizeLimit.require(directory, containerBytes);
        DiskSpace.require(directory, containerBytes);
    }

    private static void copyFile(SourceFile file, Endpoint<OutputStream> target, ContentCopier copier) {
        try (var input = Files.newInputStream(file.path())) {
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

    /**
     * Protects the selected files from being replaced. The output can refer to one of them under another path, for
     * example through a junction, so the files themselves are compared. Comparing sizes first keeps this fast.
     */
    private static void requireSeparateOutput(SourceTree tree, Path output) {
        if (!Files.exists(output)) {
            return;
        }

        try {
            long size = Files.size(output);
            for (SourceFile file : tree.files()) {
                if (file.entry().size() == size && Files.isSameFile(file.path(), output)) {
                    throw new FileProcessingException(FileProblem.OUTPUT_IS_SOURCE, output);
                }
            }
        } catch (IOException e) {
            throw new FileProcessingException(e, output);
        }
    }

    private record Output(PendingFile file, OperationMonitor monitor) {
    }
}
