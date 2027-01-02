package com.cipher.ui;

import com.cipher.container.EncryptionSuite;
import com.cipher.container.KeyDerivationAlgorithm;
import com.cipher.operation.OperationTask;
import com.cipher.operation.OperationType;
import com.cipher.service.ContainerName;
import com.cipher.service.DefaultDestination;
import com.cipher.service.EncryptionRequest;
import com.cipher.service.EncryptionResult;
import com.cipher.service.EncryptionService;
import com.cipher.ui.control.DirectoryField;
import com.cipher.ui.control.Fact;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import javafx.fxml.FXML;
import javafx.scene.Node;
import javafx.scene.control.TextField;

/**
 * Controls the Encrypt screen.
 */
public final class EncryptController {

    private final InterfaceContext context;
    private final EncryptionService service;
    private SuggestedText suggestedName;
    private SuggestedText suggestedDirectory;
    private OperationForm form;

    @FXML
    private EncryptionQueueController queueController;
    @FXML
    private Node options;
    @FXML
    private NewPassphraseController passphraseController;
    @FXML
    private TextField nameField;
    @FXML
    private DirectoryField directoryField;
    @FXML
    private Fact encryption;
    @FXML
    private Fact keyDerivation;
    @FXML
    private OperationActions actions;
    @FXML
    private OperationPane operationPane;

    /**
     * Creates the controller.
     *
     * @param context the shared collaborators
     * @param service the encryption service
     */
    public EncryptController(InterfaceContext context, EncryptionService service) {
        this.context = context;
        this.service = service;
    }

    @FXML
    private void initialize() {
        suggestedName = new SuggestedText(nameField.textProperty());
        suggestedDirectory = new SuggestedText(directoryField.textProperty());
        form = new OperationForm(
                context.operations(), new OperationForm.View(options, actions, operationPane), this::blocker);
        queueController.setOnChanged(this::followQueue);
        passphraseController.setOnChanged(form::refresh);
        passphraseController.setOnSubmit(actions::start);
        nameField.textProperty().subscribe(() -> form.refresh());
        directoryField.textProperty().subscribe(() -> form.refresh());
        directoryField.setFolderSelector(context.dialogs()::selectFolder);
        encryption.setValue(EncryptionSuite.AES_256_GCM_HKDF_STREAMING.displayName());
        keyDerivation.setValue(KeyDerivationAlgorithm.PBKDF2_HMAC_SHA256.displayName());
    }

    @FXML
    private void encrypt() {
        form.startIfReady(this::startEncryption);
    }

    @FXML
    private void reset() {
        passphraseController.clear();
        suggestedName.restore();
        suggestedDirectory.restore();
        suggestOutput(); // The default destination may have changed since the last suggestion.
        operationPane.hide();
        passphraseController.focusInput();
    }

    private void startEncryption() {
        var output = directoryField.directory().orElseThrow().resolve(ContainerName.toFilename(nameField.getText()));
        boolean exists = Files.exists(output);
        if (!exists || confirmReplacement(output)) {
            start(new EncryptionRequest(
                    queueController.paths(), output, passphraseController.copyPassphrase(), exists));
        }
    }

    private boolean confirmReplacement(Path output) {
        return context.dialogs().confirm(
                "Replace the existing container?",
                output.getFileName() + " already exists in this folder. Its current contents will be lost.",
                "Replace");
    }

    private void start(EncryptionRequest request) {
        var task = new OperationTask<>(OperationType.ENCRYPTION, monitor -> service.encrypt(request, monitor));
        form.start(task, request.passphrase(), new PaneObserver<>(operationPane, this::showResult));
    }

    private void showResult(EncryptionResult result) {
        var skipped = result.skippedLinks() == 0
                ? ""
                : " " + DisplayFormat.count(result.skippedLinks(), "link") + " left out.";
        operationPane.showSuccess(
                "Container created",
                DisplayFormat.totals(result) + " secured in " + result.container().getFileName() + "." + skipped
                        + "\nYour original files are unchanged.",
                new ResultLocation(result.container().getParent(), Optional.of(result.container())));
        passphraseController.clear();
        queueController.clear();
    }

    private Optional<String> blocker() {
        return queueController.blocker()
                .or(passphraseController::blocker)
                .or(this::nameBlocker)
                .or(directoryField::destinationBlocker);
    }

    private Optional<String> nameBlocker() {
        if (ContainerName.isTooLong(nameField.getText())) {
            return Optional.of("Shorten the container name.");
        }

        return ContainerName.isValid(nameField.getText())
                ? Optional.empty()
                : Optional.of("Enter a valid container name.");
    }

    private void followQueue() {
        suggestOutput();
        form.refresh();
    }

    private void suggestOutput() {
        List<Path> paths = queueController.paths();
        suggestedName.suggest(ContainerName.suggestFor(paths));
        suggestedDirectory.suggest(paths.stream().findFirst().flatMap(this::defaultDestination));
    }

    private Optional<Path> defaultDestination(Path firstItem) {
        return DefaultDestination.forSource(context.settings().current().encryptionDirectory(), firstItem);
    }
}
