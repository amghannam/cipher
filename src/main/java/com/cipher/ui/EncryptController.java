package com.cipher.ui;

import com.cipher.crypto.Passphrase;
import com.cipher.crypto.PassphraseStrengthEstimator;
import com.cipher.operation.OperationTask;
import com.cipher.operation.OperationType;
import com.cipher.service.ContainerName;
import com.cipher.service.EncryptionRequest;
import com.cipher.service.EncryptionResult;
import com.cipher.service.EncryptionService;
import com.cipher.ui.control.DirectoryField;
import com.cipher.ui.control.PassphraseField;
import com.cipher.ui.control.StrengthMeter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import javafx.fxml.FXML;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;

/**
 * Controls the Encrypt screen.
 */
public final class EncryptController {

    private final InterfaceContext context;
    private final EncryptionService service;
    private SuggestedText suggestedName;
    private SuggestedText suggestedDirectory;

    @FXML
    private EncryptionQueueController queueController;
    @FXML
    private Node options;
    @FXML
    private PassphraseField passphraseField;
    @FXML
    private PassphraseField confirmationField;
    @FXML
    private StrengthMeter strengthMeter;
    @FXML
    private TextField nameField;
    @FXML
    private DirectoryField directoryField;
    @FXML
    private Button encryptButton;
    @FXML
    private Label hint;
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
        queueController.setOnChanged(this::followQueue);
        passphraseField.addEditListener(_ -> {
            rateStrength();
            refresh();
        });
        confirmationField.addEditListener(_ -> refresh());
        confirmationField.setOnSubmit(encryptButton::fire);
        nameField.textProperty().subscribe(() -> refresh());
        directoryField.textProperty().subscribe(() -> refresh());
        directoryField.setFolderSelector(context.dialogs()::selectFolder);
        operationPane.setOnCancel(context.operations()::cancel);
        context.operations().activeProperty().subscribe(active -> {
            options.setDisable(active != null);
            refresh();
        });
    }

    @FXML
    private void encrypt() {
        Path output = directoryField.directory().orElseThrow().resolve(ContainerName.toFilename(nameField.getText()));
        boolean exists = Files.exists(output);
        if (!exists || confirmReplacement(output)) {
            start(new EncryptionRequest(
                    queueController.paths(), output, passphraseField.copyPassphrase(), exists));
        }
    }

    @FXML
    private void reset() {
        passphraseField.clear();
        confirmationField.clear();
        suggestedName.restore();
        suggestedDirectory.restore();
        suggestOutput(); // The default destination may have changed since the last suggestion.
        operationPane.hide();
        passphraseField.focusInput();
    }

    private boolean confirmReplacement(Path output) {
        return context.dialogs().confirm(
                "Replace the existing container?",
                output.getFileName() + " already exists in this folder. Its current contents will be lost.",
                "Replace");
    }

    private void start(EncryptionRequest request) {
        operationPane.begin();
        context.operations().start(new OperationTask<>(OperationType.ENCRYPTION, monitor -> {
            try (Passphrase _ = request.passphrase()) {
                return service.encrypt(request, monitor);
            }
        }), new PaneObserver<>(operationPane, this::showResult));
    }

    private void showResult(EncryptionResult result) {
        String skipped = result.skippedLinks() == 0
                ? ""
                : " " + DisplayFormat.count(result.skippedLinks(), "link") + " left out.";
        operationPane.showSuccess(
                "Container created",
                DisplayFormat.count(result.itemCount(), "item") + ", " + DisplayFormat.bytes(result.processedBytes())
                        + " secured in " + result.container().getFileName() + "." + skipped
                        + "\nYour original files are unchanged.",
                result.container().getParent());
        passphraseField.clear();
        confirmationField.clear();
        queueController.clear();
    }

    private void refresh() {
        Optional<String> blocker = blocker();
        encryptButton.setDisable(blocker.isPresent());
        hint.setText(blocker.orElse("Ready. There is no way to recover a lost passphrase."));
    }

    private Optional<String> blocker() {
        if (context.operations().isBusy()) {
            return Optional.of("Another operation is running.");
        }

        return queueController.blocker().or(this::passphraseBlocker).or(this::outputBlocker);
    }

    private Optional<String> passphraseBlocker() {
        try (Passphrase passphrase = passphraseField.copyPassphrase();
             Passphrase confirmation = confirmationField.copyPassphrase()) {
            if (!passphrase.meetsMinimumLength()) {
                return Optional.of(
                        "Enter a passphrase of at least " + Passphrase.MINIMUM_LENGTH + " characters.");
            }

            return passphrase.matches(confirmation)
                    ? Optional.empty()
                    : Optional.of("Repeat the same passphrase to confirm it.");
        }
    }

    private Optional<String> outputBlocker() {
        if (!ContainerName.isValid(nameField.getText())) {
            return Optional.of("Enter a valid container name.");
        }

        return directoryField.directory().isPresent()
                ? Optional.empty()
                : Optional.of("Select an existing destination folder.");
    }

    private void rateStrength() {
        try (Passphrase passphrase = passphraseField.copyPassphrase()) {
            if (passphrase.isEmpty()) {
                strengthMeter.clear();
            } else {
                strengthMeter.show(PassphraseStrengthEstimator.estimate(passphrase));
            }
        }
    }

    private void followQueue() {
        suggestOutput();
        refresh();
    }

    private void suggestOutput() {
        List<Path> paths = queueController.paths();
        suggestedName.suggest(ContainerName.suggestFor(paths));
        suggestedDirectory.suggest(paths.isEmpty() ? "" : suggestDirectory(paths.getFirst()));
    }

    private String suggestDirectory(Path firstItem) {
        return SettingsModel.existingDirectory(context.settings().current().encryptionDirectory())
                .or(() -> Optional.ofNullable(firstItem.getParent()))
                .map(Path::toString)
                .orElse("");
    }
}
