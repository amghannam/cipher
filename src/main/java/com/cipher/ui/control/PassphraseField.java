package com.cipher.ui.control;

import com.cipher.crypto.Passphrase;
import javafx.application.Platform;
import javafx.beans.InvalidationListener;
import javafx.scene.control.Label;
import javafx.scene.control.ToggleButton;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;

/**
 * An input for passphrases with a visibility toggle and a Caps Lock warning.
 *
 * <p>JavaFX keeps the text of input controls in memory that an application cannot overwrite. {@link #clear()} releases
 * the text, but the Java runtime decides when it actually disappears.
 */
public final class PassphraseField extends InputField {

    private final MaskedTextField input;
    private final ToggleButton visibility;
    private final Label capsLockWarning = new Label("Caps Lock is on");

    /**
     * Creates an empty field that masks its text.
     */
    public PassphraseField() {
        this(new MaskedTextField(), new ToggleButton());
    }

    private PassphraseField(MaskedTextField input, ToggleButton visibility) {
        super(input, visibility);
        this.input = input;
        this.visibility = visibility;
        showIcon(visibility, new Icon("eye"), "Show or hide the passphrase");
        visibility.setAccessibleText("Show passphrase");
        visibility.selectedProperty().subscribe(input::setRevealed);

        capsLockWarning.getStyleClass().add("warning-text");
        Visibility.collapseWhenHidden(capsLockWarning);
        capsLockWarning.setVisible(false);
        getChildren().add(capsLockWarning);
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

    private void updateCapsLockWarning() {
        capsLockWarning.setVisible(input.isFocused() && Platform.isKeyLocked(KeyCode.CAPS).orElse(false));
    }
}
