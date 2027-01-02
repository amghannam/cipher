package com.cipher.ui;

import com.cipher.container.EntryPath;
import com.cipher.container.Manifest;
import com.cipher.service.ContentSelection;
import com.cipher.service.InspectionService;
import com.cipher.ui.control.Visibility;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;

/**
 * Controls whether everything in a container is restored, or only the files and folders that the user selects.
 */
public final class ContentChoiceController {

    private final InterfaceContext context;
    private final InspectionService service;
    private final LatestQuery listings = new LatestQuery();
    private ContentSelection selection = ContentSelection.everything();
    private ContainerInput input;
    private Runnable changeListener = () -> {
    };
    private OperationPane pane;
    private boolean reading;

    @FXML
    private Label summary;
    @FXML
    private Button selectButton;
    @FXML
    private Button everythingButton;

    /**
     * Creates the controller.
     *
     * @param context the shared collaborators
     * @param service the service that lists the contents
     */
    public ContentChoiceController(InterfaceContext context, InspectionService service) {
        this.context = context;
        this.service = service;
    }

    @FXML
    private void initialize() {
        Visibility.collapseWhenHidden(everythingButton);
    }

    /**
     * Connects the choice to the container it applies to. Selecting another container resets it.
     *
     * @param source    the container and its passphrase
     * @param onChanged the callback for changes that can affect whether the operation can start
     * @param results   the pane that shows failures to read the contents
     */
    void connect(ContainerInput source, Runnable onChanged, OperationPane results) {
        input = source;
        changeListener = onChanged;
        pane = results;
        source.passphrase().addEditListener(_ -> updateButton());
        source.selection().inspectionProperty().subscribe(_ -> selectEverything());
    }

    /**
     * Returns what to restore.
     *
     * @return the selection
     */
    ContentSelection selection() {
        return selection;
    }

    /**
     * Explains why the operation has to wait.
     *
     * @return the reason, or an empty result if the choice is complete
     */
    Optional<String> blocker() {
        return reading ? Optional.of("Reading the list of contents.") : Optional.empty();
    }

    /**
     * Returns to restoring the complete contents.
     */
    @FXML
    void selectEverything() {
        listings.discard();
        choose(ContentSelection.everything(), "Everything in the container");
    }

    @FXML
    private void selectItems() {
        pane.hide(); // An earlier failure may no longer apply.
        reading = true;
        updateButton();
        changeListener.run();
        var container = input.container();
        var passphrase = input.copyPassphrase();
        listings.run(() -> {
            try (passphrase) {
                return service.listContents(container, passphrase);
            }
        }, contents -> offer(container, contents), failure -> {
            finishReading();
            pane.showFailure(failure);
        });
    }

    private void offer(Path container, Manifest contents) {
        finishReading();
        if (isSignedOut()) {
            return; // No name may be shown anymore.
        }

        List<EntryPath> selected = context.dialogs().selectContents(contents);
        boolean isCurrent = input.isSelected(container); // Another one may have been loaded behind the dialog.
        if (isCurrent && !selected.isEmpty()) {
            choose(ContentSelection.of(selected), DisplayFormat.count(selected.size(), "selected item"));
        }
    }

    private boolean isSignedOut() {
        return summary.getScene() == null || summary.getScene().getRoot().isDisabled();
    }

    private void choose(ContentSelection newSelection, String description) {
        selection = newSelection;
        summary.setText(description);
        everythingButton.setVisible(newSelection != ContentSelection.everything());
        finishReading();
    }

    private void finishReading() {
        reading = false;
        updateButton();
        changeListener.run();
    }

    private void updateButton() {
        selectButton.setDisable(reading || input.blocker().isPresent());
    }
}
