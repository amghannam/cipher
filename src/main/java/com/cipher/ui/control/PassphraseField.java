package com.cipher.ui.control;

import com.cipher.crypto.Passphrase;
import javafx.application.Platform;
import javafx.beans.InvalidationListener;
import javafx.scene.control.ContentDisplay;
import javafx.scene.control.Label;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.Tooltip;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

/**
 * An input for passphrases with a visibility toggle and a Caps Lock warning.
 *
 * <p>JavaFX keeps the text of input controls in memory that an application cannot overwrite. {@link #clear()} releases
 * the text, but the Java runtime decides when it actually disappears.
 */
public final class PassphraseField extends VBox {

    private final MaskedTextField input = new MaskedTextField();
    private final ToggleButton visibility = new ToggleButton();
    private final Label capsLockWarning = new Label("Caps Lock is on");

    /**
     * Creates an empty field that masks its text.
     */
    public PassphraseField() {
        var row = new HBox(input, createVisibilityToggle());
        row.getStyleClass().add("input-group");
        HBox.setHgrow(input, Priority.ALWAYS);
        capsLockWarning.getStyleClass().add("warning-text");
        capsLockWarning.managedProperty().bind(capsLockWarning.visibleProperty());
        capsLockWarning.setVisible(false);
        getChildren().addAll(row, capsLockWarning);
        getStyleClass().add("passphrase-field");

        input.addEventHandler(KeyEvent.KEY_PRESSED, _ -> updateCapsLockWarning());
        input.addEventHandler(KeyEvent.KEY_RELEASED, _ -> updateCapsLockWarning());
        input.focusedProperty().addListener(_ -> updateCapsLockWarning());
    }

    /**
     * Copies the current text into a passphrase without creating an intermediate string.
     *
     * @return the passphrase, which the caller must close
     */
    public Passphrase copyPassphrase() {
        return Passphrase.copyOf(input.getCharacters());
    }

    /**
     * Replaces the text. The masking stays as it is.
     *
     * @param text the new text
     */
    public void setText(String text) {
        input.setText(text);
    }

    /**
     * Returns whether no text is entered.
     *
     * @return {@code true} if the field is empty
     */
    public boolean isEmpty() {
        return input.getLength() == 0;
    }

    /**
     * Empties the field and masks it again.
     */
    public void clear() {
        input.clear();
        visibility.setSelected(false);
    }

    /**
     * Moves the keyboard focus into the field and selects its text.
     */
    public void focusInput() {
        input.requestFocus();
        input.selectAll();
    }

    /**
     * Registers a listener for edits.
     *
     * @param listener the listener
     */
    public void addEditListener(InvalidationListener listener) {
        input.textProperty().addListener(listener);
    }

    /**
     * Sets the action for the Enter key.
     *
     * @param action the action
     */
    public void setOnSubmit(Runnable action) {
        input.setOnAction(_ -> action.run());
    }

    /**
     * Returns the hint shown while the field is empty.
     *
     * @return the prompt text
     */
    public String getPromptText() {
        return input.getPromptText();
    }

    /**
     * Sets the hint shown while the field is empty, which also serves as the accessible name.
     *
     * @param text the prompt text
     */
    public void setPromptText(String text) {
        input.setPromptText(text);
        input.setAccessibleText(text);
    }

    private ToggleButton createVisibilityToggle() {
        var eye = new Region();
        eye.getStyleClass().addAll("icon", "icon-eye");
        visibility.setGraphic(eye);
        visibility.setContentDisplay(ContentDisplay.GRAPHIC_ONLY);
        visibility.getStyleClass().add("icon-button");
        visibility.setTooltip(new Tooltip("Show or hide the passphrase"));
        visibility.setAccessibleText("Show passphrase");
        visibility.selectedProperty().subscribe(input::setRevealed);
        return visibility;
    }

    private void updateCapsLockWarning() {
        capsLockWarning.setVisible(input.isFocused() && Platform.isKeyLocked(KeyCode.CAPS).orElse(false));
    }
}
