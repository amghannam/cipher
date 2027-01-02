package com.cipher.ui;

import com.cipher.container.Manifest;
import com.cipher.operation.FailureDescription;
import com.cipher.operation.OperationTask;
import com.cipher.operation.OperationType;
import com.cipher.service.InspectionService;
import com.cipher.service.VerificationResult;
import com.cipher.ui.control.PassphraseField;
import com.cipher.ui.control.StatusLabel;
import com.cipher.ui.control.Tone;
import com.cipher.ui.control.Visibility;
import java.nio.file.Path;
import javafx.fxml.FXML;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;

/**
 * Controls the Inspect screen.
 */
public final class InspectController {

    private final InterfaceContext context;
    private final InspectionService service;
    private ContainerInput input;
    private OperationForm form;
    private Manifest contents;

    @FXML
    private ContainerSelectionController selectionController;
    @FXML
    private Node options;
    @FXML
    private StatusLabel integrity;
    @FXML
    private Label integrityExplanation;
    @FXML
    private Button contentsButton;
    @FXML
    private PassphraseField passphraseField;
    @FXML
    private OperationActions actions;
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
        Visibility.collapseWhenHidden(contentsButton);
        input = new ContainerInput(selectionController, passphraseField);
        form = new OperationForm(
                context.operations(), new OperationForm.View(options, actions, operationPane), input::blocker);
        input.connect(form, actions);
        showUnverified();
        selectionController.inspectionProperty().subscribe(() -> {
            showUnverified();
            form.refresh();
        });
    }

    @FXML
    private void verify() {
        Path container = input.container();
        var passphrase = input.copyPassphrase();
        showUnverified();
        var task = new OperationTask<>(
                OperationType.VERIFICATION, monitor -> service.verify(container, passphrase, monitor));
        form.start(task, passphrase, new PaneObserver<>(
                operationPane, result -> showVerified(container, result), failure -> showFailure(container, failure)));
    }

    @FXML
    private void reset() {
        input.clear();
        showUnverified();
        operationPane.hide();
    }

    @FXML
    private void showContents() {
        context.dialogs().showContents(contents);
    }

    private void showUnverified() {
        offerContents(null);
        integrity.show(Tone.NEUTRAL, "Not verified");
        integrityExplanation.setText("Enter the passphrase to authenticate every byte without restoring any files.");
    }

    private void showVerified(Path container, VerificationResult result) {
        operationPane.hide();
        passphraseField.clear();
        if (input.isSelected(container)) {
            integrity.show(Tone.SUCCESS, "Integrity verified");
            integrityExplanation.setText(
                    "The container is complete and unmodified. It holds " + DisplayFormat.totals(result) + ".");
            offerContents(result.contents());
        }
    }

    private void offerContents(Manifest verified) {
        contents = verified;
        contentsButton.setVisible(verified != null);
    }

    private void showFailure(Path container, FailureDescription failure) {
        if (input.isSelected(container)) {
            integrity.show(Tone.ERROR, "Verification failed");
            integrityExplanation.setText(failure.summary());
        }
    }
}
