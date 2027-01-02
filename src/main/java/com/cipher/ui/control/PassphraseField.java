package com.cipher.ui.control;

import com.cipher.crypto.Passphrase;
import javafx.application.Platform;
import javafx.beans.InvalidationListener;
import javafx.scene.control.Label;
import javafx.scene.control.ToggleButton;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;

/**
 * An input for passphrases with a visibility toggle, and warnings about Caps Lock and characters
 * that are easily overlooked.
 *
 * <p>JavaFX keeps the text of input controls in memory that an application cannot overwrite. {@link #clear()} releases
 * the text, but the Java runtime decides when it actually disappears.
 */
public final class PassphraseField extends InputField {

    private static final String SURROUNDING_SPACE = "Starts or ends with a space, which is part of the passphrase";
    private static final String INVISIBLE_CHARACTER = "Contains an invisible character or an unusual space";

    private final MaskedTextField input;
    private final ToggleButton visibility;
    private final Label capsLockWarning = new Label("Caps Lock is on");
    private final Label characterWarning = new Label();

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

        addWarning(capsLockWarning);
        addWarning(characterWarning);
        getStyleClass().add("passphrase-field");
        observeInput();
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

    private void observeInput() {
        input.addEventHandler(KeyEvent.KEY_PRESSED, _ -> updateCapsLockWarning());
        input.addEventHandler(KeyEvent.KEY_RELEASED, _ -> updateCapsLockWarning());
        input.focusedProperty().addListener(_ -> updateCapsLockWarning());
        input.focusedProperty().addListener(_ -> updateCharacterWarning());
        addEditListener(_ -> updateCharacterWarning());
    }

    private void addWarning(Label warning) {
        warning.getStyleClass().add("warning-text");
        warning.setWrapText(true);
        Visibility.collapseWhenHidden(warning);
        warning.setVisible(false);
        getChildren().add(warning);
    }

    /**
     * Warns after the input is complete, because a space between two words is at the end while the user is typing.
     */
    private void updateCharacterWarning() {
        try (var passphrase = copyPassphrase()) {
            boolean invisible = passphrase.hasInvisibleCharacter();
            characterWarning.setText(invisible ? INVISIBLE_CHARACTER : SURROUNDING_SPACE);
            characterWarning.setVisible(!input.isFocused() && (invisible || passphrase.hasSurroundingSpace()));
        }
    }

    private void updateCapsLockWarning() {
        capsLockWarning.setVisible(input.isFocused() && Platform.isKeyLocked(KeyCode.CAPS).orElse(false));
    }
}
