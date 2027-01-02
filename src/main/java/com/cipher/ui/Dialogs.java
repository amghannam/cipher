package com.cipher.ui;

import com.cipher.operation.LeftoverOutput;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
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

    private void showUntilClosed(Dialog<Void> dialog) {
        dialog.getDialogPane().getButtonTypes().add(new ButtonType("Close", ButtonData.CANCEL_CLOSE));
        prepare(dialog);
        dialog.showAndWait();
    }

    private List<Path> browse(BrowserMode mode, Path start) {
        var browser = new FileBrowserPane(mode);
        Dialog<List<Path>> dialog = createBrowserDialog(mode, browser);
        browser.open(Files.isDirectory(start) ? start : BrowserLocation.home());

        List<Path> selected = dialog.showAndWait().orElse(List.of());
        browser.folder().ifPresent(folder -> lastFolder = folder);
        return selected;
    }

    private Dialog<List<Path>> createBrowserDialog(BrowserMode mode, FileBrowserPane browser) {
        var action = new ButtonType(mode.action(), ButtonData.OK_DONE);
        var dialog = new Dialog<List<Path>>();
        dialog.setHeaderText(mode.title());
        dialog.setResizable(true);
        dialog.setResultConverter(choice -> choice == action ? browser.selection() : List.of());
        dialog.setOnShown(_ -> browser.focusContents());
        dialog.getDialogPane().setContent(browser);
        dialog.getDialogPane().getButtonTypes().addAll(action, new ButtonType("Cancel", ButtonData.CANCEL_CLOSE));
        prepare(dialog);
        connectConfirmation((Button) dialog.getDialogPane().lookupButton(action), browser);
        return dialog;
    }

    private static void connectConfirmation(Button confirmation, FileBrowserPane browser) {
        confirmation.setDefaultButton(false); // The Enter key opens the selected folder instead.
        confirmation.disableProperty().bind(browser.readyProperty().not());
        browser.setOnConfirmed(confirmation::fire);
    }

    private void prepare(Dialog<?> dialog) {
        var pane = dialog.getDialogPane();
        Theme.apply(pane.getScene(), pane.getStylesheets());
        dialog.setTitle(ApplicationInfo.NAME);
        dialog.initOwner(owner);
    }
}
