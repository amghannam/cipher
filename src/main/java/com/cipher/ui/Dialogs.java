package com.cipher.ui;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import javafx.application.ColorScheme;
import javafx.scene.control.Alert;
import javafx.scene.control.Alert.AlertType;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar.ButtonData;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.DialogPane;
import javafx.stage.Stage;

/**
 * Shows modal dialogs in the style of the application.
 */
public final class Dialogs {

    /**
     * The style sheet shared by all windows.
     */
    public static final String STYLE_SHEET = "/css/cipher.css";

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
        ButtonType confirmation = new ButtonType(action, ButtonData.OK_DONE);
        ButtonType refusal = new ButtonType("Go back", ButtonData.CANCEL_CLOSE);
        Alert alert = new Alert(AlertType.NONE, consequence, refusal, confirmation);
        alert.setHeaderText(question);
        prepare(alert);

        // The Enter key must not trigger the action, which cannot be undone.
        ((Button) alert.getDialogPane().lookupButton(confirmation)).setDefaultButton(false);
        Button refusalButton = (Button) alert.getDialogPane().lookupButton(refusal);
        refusalButton.setDefaultButton(true);
        refusalButton.requestFocus();

        Optional<ButtonType> choice = alert.showAndWait();
        return choice.filter(confirmation::equals).isPresent();
    }

    /**
     * Shows information about the application.
     */
    public void showAbout() {
        Dialog<Void> dialog = new Dialog<>();
        AboutPane content = new AboutPane();
        dialog.getDialogPane().setContent(content);
        dialog.getDialogPane().getButtonTypes().add(new ButtonType("Close", ButtonData.CANCEL_CLOSE));
        prepare(dialog);
        dialog.showAndWait();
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

    private List<Path> browse(BrowserMode mode, Path start) {
        FileBrowserPane browser = new FileBrowserPane(mode);
        Dialog<List<Path>> dialog = createBrowserDialog(mode, browser);
        browser.open(Files.isDirectory(start) ? start : BrowserLocation.home());

        List<Path> selected = dialog.showAndWait().orElse(List.of());
        browser.folder().ifPresent(folder -> lastFolder = folder);
        return selected;
    }

    private Dialog<List<Path>> createBrowserDialog(BrowserMode mode, FileBrowserPane browser) {
        ButtonType action = new ButtonType(mode.action(), ButtonData.OK_DONE);
        Dialog<List<Path>> dialog = new Dialog<>();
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
        DialogPane pane = dialog.getDialogPane();
        pane.getStylesheets().add(Dialogs.class.getResource(STYLE_SHEET).toExternalForm());
        pane.getScene().getPreferences().setColorScheme(ColorScheme.DARK);
        dialog.setTitle("CIPHER");
        dialog.initOwner(owner);
    }
}
