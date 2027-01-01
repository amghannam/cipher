package com.cipher.ui;

import com.cipher.crypto.Passphrase;
import com.cipher.operation.FailureDescription;
import com.cipher.operation.OperationObserver;
import com.cipher.operation.OperationTask;
import com.cipher.operation.OperationType;
import com.cipher.operation.ProgressSnapshot;
import com.cipher.service.InspectionService;
import com.cipher.service.VerificationResult;
import com.cipher.ui.control.PassphraseField;
import com.cipher.ui.control.StatusLabel;
import com.cipher.ui.control.Tone;
import javafx.fxml.FXML;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;

import java.nio.file.Path;
import java.util.Optional;

/**
 * Controls the Inspect screen.
 */
public final class InspectController {

    private final InterfaceContext context;
    private final InspectionService service;

    @FXML
    private ContainerSelectionController selectionController;
    @FXML
    private Node options;
    @FXML
    private StatusLabel integrity;
    @FXML
    private Label integrityExplanation;
    @FXML
    private PassphraseField passphraseField;
    @FXML
    private Button verifyButton;
    @FXML
    private Label hint;
    @FXML
    private OperationPane operationPane;

    /**
     * Creates the controller.
     *
     * @param context the shared collaborators
     * @param service the inspection service
     */
    public InspectController(InterfaceContext context, InspectionService service) {
        this.context = context;
        this.service = service;
    }

    @FXML
    private void initialize() {
        selectionController.inspectionProperty().subscribe(() -> {
            showUnverified();
            refresh();
        });
        passphraseField.addEditListener(_ -> refresh());
        passphraseField.setOnSubmit(verifyButton::fire);
        operationPane.setOnCancel(context.operations()::cancel);
        context.operations().activeProperty().subscribe(active -> {
            options.setDisable(active != null);
            refresh();
        });
    }

    @FXML
    private void verify() {
        Path container = selectionController.validContainer().orElseThrow();
        Passphrase passphrase = passphraseField.copyPassphrase();
        showUnverified();
        operationPane.begin();
        context.operations().start(new OperationTask<>(OperationType.VERIFICATION, monitor -> {
            try (passphrase) {
                return service.verify(container, passphrase, monitor);
            }
        }), new VerificationObserver());
    }

    @FXML
    private void reset() {
        selectionController.clear();
        passphraseField.clear();
        showUnverified();
        operationPane.hide();
    }

    private void showUnverified() {
        integrity.show(Tone.NEUTRAL, "Not verified");
        integrityExplanation.setText("Enter the passphrase to authenticate every byte without restoring any files.");
    }

    private void refresh() {
        Optional<String> blocker = blocker();
        verifyButton.setDisable(blocker.isPresent());
        hint.setText(blocker.orElse("Ready. Nothing is written to disk during verification."));
    }

    private Optional<String> blocker() {
        if (context.operations().isBusy()) {
            return Optional.of("Another operation is running.");
        }

        if (selectionController.validContainer().isEmpty()) {
            return Optional.of("Select a valid container to continue.");
        }

        return passphraseField.isEmpty()
                ? Optional.of("Enter the passphrase of this container.")
                : Optional.empty();
    }

    /**
     * Reflects the outcome in the integrity status in addition to the operation pane.
     */
    private final class VerificationObserver implements OperationObserver<VerificationResult> {

        @Override
        public void onProgress(ProgressSnapshot progress) {
            operationPane.showProgress(progress);
        }

        @Override
        public void onSuccess(VerificationResult result) {
            String contents = DisplayFormat.count(result.itemCount(), "item") + ", "
                    + DisplayFormat.bytes(result.processedBytes());
            integrity.show(Tone.SUCCESS, "Integrity verified");
            integrityExplanation.setText("The container is complete and unmodified. It holds " + contents + ".");
            operationPane.hide();
            passphraseField.clear();
        }

        @Override
        public void onFailure(FailureDescription failure) {
            integrity.show(Tone.ERROR, "Verification failed");
            integrityExplanation.setText(failure.summary());
            operationPane.showFailure(failure);
        }

        @Override
        public void onCancelled() {
            operationPane.showCancelled();
        }
    }
}
