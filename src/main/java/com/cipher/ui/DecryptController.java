package com.cipher.ui;

import com.cipher.operation.OperationTask;
import com.cipher.operation.OperationType;
import com.cipher.service.ContainerInspection;
import com.cipher.service.DecryptionRequest;
import com.cipher.service.DecryptionResult;
import com.cipher.service.DecryptionService;
import com.cipher.ui.control.DirectoryField;
import com.cipher.ui.control.PassphraseField;
import java.nio.file.Path;
import java.util.Optional;
import javafx.fxml.FXML;
import javafx.scene.Node;

/**
 * Controls the Decrypt screen.
 */
public final class DecryptController {

    private final InterfaceContext context;
    private final DecryptionService service;
    private DestinationInput destination;
    private ContainerInput input;
    private OperationForm form;

    @FXML
    private ContainerSelectionController selectionController;
    @FXML
    private Node options;
    @FXML
    private PassphraseField passphraseField;
    @FXML
    private ContentChoiceController contentsController;
    @FXML
    private DirectoryField directoryField;
    @FXML
    private OperationActions actions;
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
        destination = new DestinationInput(directoryField, () -> form.refresh());
        input = new ContainerInput(selectionController, passphraseField);
        form = new OperationForm(
                context.operations(), new OperationForm.View(options, actions, operationPane), this::blocker);
        input.connect(form, actions);
        contentsController.connect(input, form::refresh, operationPane::showFailure);
        selectionController.inspectionProperty().subscribe(inspection -> {
            suggestDirectory(inspection);
            form.refresh();
        });
        directoryField.setFolderSelector(context.dialogs()::selectFolder);
    }

    @FXML
    private void decrypt() {
        destination.recheck(() -> form.startIfReady(this::startDecryption));
    }

    @FXML
    private void reset() {
        input.clear();
        contentsController.selectEverything();
        destination.clear();
        operationPane.hide();
    }

    private void startDecryption() {
        var request = new DecryptionRequest(
                input.container(), destination.folder(), input.copyPassphrase(), contentsController.selection());
        var task = new OperationTask<>(OperationType.DECRYPTION, monitor -> service.decrypt(request, monitor));
        form.start(task, request.passphrase(), new PaneObserver<>(operationPane, this::showResult));
    }

    private void showResult(DecryptionResult result) {
        operationPane.showSuccess(
                "Files restored",
                DisplayFormat.totals(result) + " authenticated and restored to the folder "
                        + result.directory().getFileName() + ".",
                new ResultLocation(result.directory(), result.onlyItem()));
        passphraseField.clear();
        contentsController.selectEverything();
    }

    private Optional<String> blocker() {
        return input.blocker().or(contentsController::blocker).or(destination::blocker);
    }

    /**
     * Proposes a destination for the selected container, but never replaces text that the user has entered.
     */
    private void suggestDirectory(ContainerInspection inspection) {
        if (inspection != null) {
            destination.suggestFor(
                    context.settings().current().decryptionDirectory(), Optional.of(inspection.file()));
        }
    }
}
