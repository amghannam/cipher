package com.cipher.ui;

import com.cipher.container.EntryPath;
import com.cipher.service.FolderService;
import com.cipher.ui.control.StatusLabel;
import com.cipher.ui.control.Tone;
import com.cipher.ui.control.Visibility;
import java.nio.file.Path;
import java.util.Optional;
import java.util.function.Consumer;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;

/**
 * Asks for the name of a new folder and has the service layer create it. The form takes no space while it is closed.
 */
public final class NewFolderForm extends HBox {

    private StatusLabel status;
    private Consumer<Path> creationHandler;
    private Path parentFolder;

    @FXML
    private TextField newFolderName;

    /**
     * Creates a closed form. The FXML loader calls this constructor.
     */
    public NewFolderForm() {
        ViewLoader.loadInto(this, "/fxml/new-folder-form.fxml");
        Visibility.collapseWhenHidden(this);
        setVisible(false);
    }

    /**
     * Connects the form to its surroundings.
     *
     * @param statusLabel the label that explains why a folder was not created
     * @param onCreated   the receiver of every new folder
     */
    void connect(StatusLabel statusLabel, Consumer<Path> onCreated) {
        status = statusLabel;
        creationHandler = onCreated;
    }

    /**
     * Opens the form with an empty name.
     */
    void open() {
        setVisible(true);
        newFolderName.clear();
        newFolderName.requestFocus();
    }

    /**
     * Closes the form and determines where it creates folders from now on.
     *
     * @param parent the folder that will contain new folders
     */
    void closeAndMoveTo(Path parent) {
        setVisible(false);
        parentFolder = parent;
    }

    @FXML
    private void createFolder(ActionEvent event) {
        event.consume();
        var name = newFolderName.getText().strip();
        if (parentFolder == null || !EntryPath.isSafeName(name)) {
            status.show(Tone.WARNING, "Enter a valid folder name");
            return;
        }

        var parent = parentFolder; // The user may open another folder before the task starts.
        BackgroundTasks.run(() -> FolderService.create(parent, name), this::handleCreation,
                failure -> status.show(Tone.ERROR, failure.summary()));
    }

    private void handleCreation(Optional<Path> created) {
        created.ifPresentOrElse(creationHandler, () -> status.show(Tone.WARNING, "This name is already in use"));
    }
}
