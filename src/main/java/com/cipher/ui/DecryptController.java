package com.cipher.ui;

import com.cipher.crypto.Passphrase;
import com.cipher.operation.OperationTask;
import com.cipher.operation.OperationType;
import com.cipher.service.ContainerInspection;
import com.cipher.service.DecryptionRequest;
import com.cipher.service.DecryptionResult;
import com.cipher.service.DecryptionService;
import com.cipher.ui.control.DirectoryField;
import com.cipher.ui.control.PassphraseField;
import javafx.fxml.FXML;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;

import java.nio.file.Path;
import java.util.Optional;

/**
 * Controls the Decrypt screen.
 */
public final class DecryptController {

    private final InterfaceContext context;
    private final DecryptionService service;
    private String suggestedDirectory = "";

    @FXML
    private ContainerSelectionController selectionController;
    @FXML
    private Node options;
    @FXML
    private PassphraseField passphraseField;
    @FXML
    private DirectoryField directoryField;
    @FXML
    private Button decryptButton;
    @FXML
    private Label hint;
    @FXML
    private OperationPane operationPane;

    /**
     * Creates the controller.
     *
     * @param context the shared collaborators
     * @param service the decryption service
     */
    public DecryptController(InterfaceContext context, DecryptionService service) {
        this.context = context;
        this.service = service;
    }

    /**
     * Selects a container, for example one that was opened from the file manager.
     *
     * @param container the container
     */
    public void open(Path container) {
        selectionController.select(container);
        passphraseField.focusInput();
    }

    @FXML
    private void initialize() {
        selectionController.inspectionProperty().subscribe(inspection -> {
            suggestDirectory(inspection);
            refresh();
        });
        passphraseField.addEditListener(_ -> refresh());
        passphraseField.setOnSubmit(decryptButton::fire);
        directoryField.textProperty().subscribe(() -> refresh());
        directoryField.setFolderSelector(context.dialogs()::selectFolder);
        operationPane.setOnCancel(context.operations()::cancel);
        context.operations().activeProperty().subscribe(active -> {
            options.setDisable(active != null);
            refresh();
        });
    }

    @FXML
    private void decrypt() {
        Path container = selectionController.validContainer().orElseThrow();
        Path destination = directoryField.directory().orElseThrow();
        Passphrase passphrase = passphraseField.copyPassphrase();
        DecryptionRequest request = new DecryptionRequest(container, destination, passphrase);
        operationPane.begin();
        context.operations().start(new OperationTask<>(OperationType.DECRYPTION, monitor -> {
            try (passphrase) {
                return service.decrypt(request, monitor);
            }
        }), new PaneObserver<>(operationPane, this::showResult));
    }

    @FXML
    private void reset() {
        selectionController.clear();
        passphraseField.clear();
        suggestedDirectory = "";
        directoryField.textProperty().set(suggestedDirectory);
        operationPane.hide();
    }

    private void showResult(DecryptionResult result) {
        operationPane.showSuccess(
                "Files restored",
                DisplayFormat.count(result.itemCount(), "item") + ", " + DisplayFormat.bytes(result.processedBytes())
                        + " authenticated and restored to the folder " + result.directory().getFileName() + ".",
                result.directory());
        passphraseField.clear();
    }

    private void refresh() {
        Optional<String> blocker = blocker();
        decryptButton.setDisable(blocker.isPresent());
        hint.setText(blocker.orElse("Ready. Files appear only after the whole container is authenticated."));
    }

    private Optional<String> blocker() {
        if (context.operations().isBusy()) {
            return Optional.of("Another operation is running.");
        }

        if (selectionController.validContainer().isEmpty()) {
            return Optional.of("Select a valid container to continue.");
        }

        if (passphraseField.isEmpty()) {
            return Optional.of("Enter the passphrase of this container.");
        }

        return directoryField.directory().isPresent()
                ? Optional.empty()
                : Optional.of("Select an existing destination folder.");
    }

    /**
     * Proposes a destination for the selected container, but never replaces text that the user has entered.
     */
    private void suggestDirectory(ContainerInspection inspection) {
        if (inspection == null) {
            return;
        }

        String directory = SettingsModel.existingDirectory(context.settings().current().decryptionDirectory())
                .or(() -> Optional.ofNullable(inspection.file().toAbsolutePath().getParent()))
                .map(Path::toString)
                .orElse("");
        if (directoryField.textProperty().get().equals(suggestedDirectory)) {
            directoryField.textProperty().set(directory);
        }

        suggestedDirectory = directory;
    }
}
