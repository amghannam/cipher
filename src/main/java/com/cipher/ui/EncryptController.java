package com.cipher.ui;

import com.cipher.container.ContainerEngine;
import com.cipher.container.EntryPath;
import com.cipher.crypto.Passphrase;
import com.cipher.crypto.PassphraseStrengthEstimator;
import com.cipher.operation.OperationTask;
import com.cipher.operation.OperationType;
import com.cipher.service.EncryptionRequest;
import com.cipher.service.EncryptionResult;
import com.cipher.service.EncryptionService;
import com.cipher.ui.control.DirectoryField;
import com.cipher.ui.control.PassphraseField;
import com.cipher.ui.control.StrengthMeter;
import javafx.fxml.FXML;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * Controls the Encrypt screen.
 */
public final class EncryptController {

    private static final String NAME_FOR_MULTIPLE_ITEMS = "Encrypted files";

    private final InterfaceContext context;
    private final EncryptionService service;
    private String suggestedName = "";
    private String suggestedDirectory = "";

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
        queueController.setOnChanged(() -> {
            suggestOutput();
            refresh();
        });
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
        Path output = directoryField.directory().orElseThrow().resolve(containerFilename());
        boolean exists = Files.exists(output);
        if (exists && !context.dialogs().confirm(
                "Replace the existing container?",
                output.getFileName() + " already exists in this folder. Its current contents will be lost.",
                "Replace")) {
            return;
        }

        Passphrase passphrase = passphraseField.copyPassphrase();
        EncryptionRequest request = new EncryptionRequest(queueController.paths(), output, passphrase, exists);
        operationPane.begin();
        context.operations().start(new OperationTask<>(OperationType.ENCRYPTION, monitor -> {
            try (passphrase) {
                return service.encrypt(request, monitor);
            }
        }), new PaneObserver<>(operationPane, this::showResult));
    }

    @FXML
    private void reset() {
        passphraseField.clear();
        confirmationField.clear();
        nameField.setText(suggestedName);
        directoryField.textProperty().set(suggestedDirectory);
        suggestOutput(); // The default destination may have changed since the last suggestion.
        operationPane.hide();
        passphraseField.focusInput();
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
        if (!EntryPath.isSafeName(containerFilename()) || nameField.getText().isBlank()) {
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

    private String containerFilename() {
        String name = nameField.getText().strip();
        boolean hasExtension = name.toLowerCase(Locale.ROOT).endsWith(ContainerEngine.FILE_EXTENSION);
        return hasExtension ? name : name + ContainerEngine.FILE_EXTENSION;
    }

    /**
     * Proposes an output for the current selection, but never replaces text that the user has entered.
     */
    private void suggestOutput() {
        List<Path> paths = queueController.paths();
        String name = paths.isEmpty() ? "" : suggestName(paths);
        String directory = paths.isEmpty() ? "" : suggestDirectory(paths.getFirst());

        if (nameField.getText().equals(suggestedName)) {
            nameField.setText(name);
        }

        if (directoryField.textProperty().get().equals(suggestedDirectory)) {
            directoryField.textProperty().set(directory);
        }

        suggestedName = name;
        suggestedDirectory = directory;
    }

    private static String suggestName(List<Path> paths) {
        Path first = paths.getFirst();

        if (paths.size() > 1 || first.getFileName() == null) {
            return NAME_FOR_MULTIPLE_ITEMS;
        }

        String filename = first.getFileName().toString();
        int extensionStart = filename.lastIndexOf('.');
        return extensionStart > 0 && !Files.isDirectory(first) ? filename.substring(0, extensionStart) : filename;
    }

    private String suggestDirectory(Path firstItem) {
        return SettingsModel.existingDirectory(context.settings().current().encryptionDirectory())
                .or(() -> Optional.ofNullable(firstItem.getParent()))
                .map(Path::toString)
                .orElse("");
    }
}
