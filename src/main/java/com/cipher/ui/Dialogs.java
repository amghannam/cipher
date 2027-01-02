package com.cipher.ui;

import com.cipher.container.EntryPath;
import com.cipher.container.Manifest;
import com.cipher.operation.LeftoverOutput;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import javafx.scene.Node;
import javafx.scene.control.Alert;
import javafx.scene.control.Alert.AlertType;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar.ButtonData;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

/**
 * Shows modal dialogs in the style of the application.
 */
public final class Dialogs {

    private final Stage owner;
    private Path lastFolder = BrowserLocation.home();

    /**
     * Creates the dialogs of a window.
     *
     * @param owner the window that dialogs block
     */
    public Dialogs(Stage owner) {
        this.owner = owner;
    }

    /**
     * Asks the user to confirm an action. Keeping the current state is the default choice.
     *
     * @param question    the question in a few words
     * @param consequence what will happen if the user confirms
     * @param action      the label of the confirming button
     * @return {@code true} if the user confirmed
     */
    public boolean confirm(String question, String consequence, String action) {
        var confirmation = new ButtonType(action, ButtonData.OK_DONE);
        var refusal = new ButtonType("Go back", ButtonData.CANCEL_CLOSE);
        var alert = new Alert(AlertType.NONE, consequence, refusal, confirmation);
        alert.setHeaderText(question);
        prepare(alert);

        // The Enter key must not trigger the action, which cannot be undone.
        ((Button) alert.getDialogPane().lookupButton(confirmation)).setDefaultButton(false);
        var refusalButton = (Button) alert.getDialogPane().lookupButton(refusal);
        refusalButton.setDefaultButton(true);
        refusalButton.requestFocus();

        Optional<ButtonType> choice = alert.showAndWait();
        return choice.filter(confirmation::equals).isPresent();
    }

    /**
     * Asks the user to confirm an action unless the settings say otherwise.
     *
     * @param enabled     whether the user wants to be asked
     * @param question    the question in a few words
     * @param consequence what will happen if the user confirms
     * @param action      the label of the confirming button
     * @return {@code true} if the user confirmed or does not want to be asked
     */
    public boolean confirmIfEnabled(boolean enabled, String question, String consequence, String action) {
        return !enabled || confirm(question, consequence, action);
    }

    /**
     * Shows information about the application.
     */
    public void showAbout() {
        var dialog = new Dialog<Void>();
        var content = new AboutPane();
        dialog.getDialogPane().setContent(content);
        showUntilClosed(dialog);
    }

    /**
     * Warns about temporary output that could not be deleted.
     *
     * @param leftover the remaining output
     */
    public void showLeftover(LeftoverOutput leftover) {
        var explanation = new Label(leftover.explanation());
        explanation.setWrapText(true);
        explanation.setMinHeight(Region.USE_PREF_SIZE);
        var path = new TextField(leftover.path().toString()); // Can be copied, and scrolls if it is long.
        path.setEditable(false);
        path.getStyleClass().add("technical");
        var content = new VBox(explanation, path);
        content.getStyleClass().add("leftover");

        var dialog = new Dialog<Void>();
        dialog.setHeaderText("Temporary files remain");
        dialog.getDialogPane().setContent(content);
        showUntilClosed(dialog);
    }

    /**
     * Asks the user for files.
     *
     * @return the files, or an empty list if the user cancelled
     */
    public List<Path> selectFiles() {
        return browse(BrowserMode.FILES, lastFolder);
    }

    /**
     * Asks the user for a container.
     *
     * @return the container, or an empty result if the user cancelled
     */
    public Optional<Path> selectContainer() {
        return browse(BrowserMode.CONTAINER, lastFolder).stream().findFirst();
    }

    /**
     * Asks the user for a folder.
     *
     * @param start the folder to show first, or an empty value to start where the previous selection ended
     * @return the folder, or an empty result if the user cancelled
     */
    public Optional<Path> selectFolder(Optional<Path> start) {
        return browse(BrowserMode.FOLDER, start.orElse(lastFolder)).stream().findFirst();
    }

    /**
     * Asks the user which files and folders of a container to restore.
     *
     * @param contents the contents of the container
     * @return the selected items, or an empty list if the user cancelled
     */
    public List<EntryPath> selectContents(Manifest contents) {
        return select("Select the items to restore", "Select items", new ContentsPane(contents));
    }

    /**
     * Shows the contents of a container.
     *
     * @param contents the contents of the container
     */
    public void showContents(Manifest contents) {
        var dialog = new Dialog<Void>();
        dialog.setHeaderText("Contents of the container");
        dialog.setResizable(true);
        dialog.getDialogPane().setContent(new ContentsPane(contents));
        showUntilClosed(dialog);
    }

    private void showUntilClosed(Dialog<Void> dialog) {
        dialog.getDialogPane().getButtonTypes().add(new ButtonType("Close", ButtonData.CANCEL_CLOSE));
        prepare(dialog);
        dialog.showAndWait();
    }

    private List<Path> browse(BrowserMode mode, Path start) {
        var browser = new FileBrowserPane(mode);
        browser.start(start);
        List<Path> selected = select(mode.title(), mode.action(), browser);
        browser.folder().ifPresent(folder -> lastFolder = folder);
        return selected;
    }

    private <T, P extends Node & SelectionPane<T>> List<T> select(String title, String action, P pane) {
        var confirmation = new ButtonType(action, ButtonData.OK_DONE);
        var dialog = new Dialog<List<T>>();
        dialog.setHeaderText(title);
        dialog.setResizable(true);
        dialog.setResultConverter(choice -> choice == confirmation ? pane.selection() : List.of());
        dialog.setOnShown(_ -> pane.focusContents());
        dialog.getDialogPane().setContent(pane);
        dialog.getDialogPane().getButtonTypes()
                .addAll(confirmation, new ButtonType("Cancel", ButtonData.CANCEL_CLOSE));
        prepare(dialog);
        connectConfirmation((Button) dialog.getDialogPane().lookupButton(confirmation), pane);
        return dialog.showAndWait().orElse(List.of());
    }

    private static void connectConfirmation(Button confirmation, SelectionPane<?> pane) {
        confirmation.setDefaultButton(false); // The Enter key opens the selected folder in the file browser instead.
        confirmation.disableProperty().bind(pane.readyProperty().not());
        pane.setOnConfirmed(confirmation::fire);
    }

    private void prepare(Dialog<?> dialog) {
        var pane = dialog.getDialogPane();
        Theme.apply(pane.getScene(), pane.getStylesheets());
        dialog.setTitle(ApplicationInfo.NAME);
        dialog.initOwner(owner);
    }
}
