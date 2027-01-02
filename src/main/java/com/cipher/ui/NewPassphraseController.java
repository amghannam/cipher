package com.cipher.ui;

import com.cipher.crypto.Passphrase;
import com.cipher.crypto.PassphraseGenerator;
import com.cipher.crypto.PassphrasePolicy;
import com.cipher.crypto.PassphraseProblem;
import com.cipher.crypto.PassphraseStrengthEstimator;
import com.cipher.ui.control.PassphraseField;
import com.cipher.ui.control.StrengthMeter;
import com.cipher.ui.control.Visibility;
import java.util.Optional;
import javafx.fxml.FXML;
import javafx.scene.Node;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;

/**
 * Controls the choice of a passphrase for a new container.
 *
 * <p>Users enter their own passphrase twice, which reveals typing errors. A generated passphrase is displayed instead,
 * and users confirm that they saved it. Editing or clearing the passphrase ends the display for good.
 */
public final class NewPassphraseController {

    private static final String DISPLAY_NOTICE =
            "Shown only until the container is created. Other programs can read what you copy.";
    private static final String COPY_NOTICE = "Copied to the clipboard for "
            + (int) PassphraseClipboard.LIFETIME.toSeconds() + " seconds. "
            + "You can copy it again until encryption starts.";

    private final PassphraseGenerator generator;
    private final PassphraseClipboard clipboard;
    private Runnable changeListener = () -> {
    };

    @FXML
    private PassphraseField passphraseField;
    @FXML
    private PassphraseField confirmationField;
    @FXML
    private Node generatedView;
    @FXML
    private Label generatedPassphrase;
    @FXML
    private CheckBox saved;
    @FXML
    private Label notice;
    @FXML
    private StrengthMeter strengthMeter;

    /**
     * Creates the controller.
     *
     * @param generator the source of generated passphrases
     * @param clipboard the clipboard for generated passphrases
     */
    public NewPassphraseController(PassphraseGenerator generator, PassphraseClipboard clipboard) {
        this.generator = generator;
        this.clipboard = clipboard;
    }

    /**
     * Copies the chosen passphrase.
     *
     * @return the passphrase, which the caller must close
     */
    public Passphrase copyPassphrase() {
        return passphraseField.copyPassphrase();
    }

    /**
     * Explains why the passphrase cannot be used yet.
     *
     * @return the reason, or an empty result if the passphrase is ready
     */
    public Optional<String> blocker() {
        return generatedView.isVisible() ? generatedBlocker() : enteredBlocker();
    }

    /**
     * Sets the callback for changes to the passphrase or its confirmation.
     *
     * @param listener the callback
     */
    public void setOnChanged(Runnable listener) {
        changeListener = listener;
    }

    /**
     * Sets the action for the Enter key in the confirmation.
     *
     * @param action the action
     */
    public void setOnSubmit(Runnable action) {
        confirmationField.setOnSubmit(action);
    }

    /**
     * Discards the passphrase and its confirmation. A copy on the clipboard remains until it expires.
     */
    public void clear() {
        passphraseField.clear();
        confirmationField.clear();
    }

    /**
     * Moves the keyboard focus into the passphrase field.
     */
    public void focusInput() {
        passphraseField.focusInput();
    }

    @FXML
    private void initialize() {
        Visibility.collapseWhenHidden(confirmationField, generatedView);
        showGenerated("");
        passphraseField.addEditListener(_ -> {
            showGenerated("");
            rateStrength();
            changeListener.run();
        });
        confirmationField.addEditListener(_ -> changeListener.run());
        saved.selectedProperty().addListener(_ -> changeListener.run());
    }

    @FXML
    private void generate() {
        var passphrase = generator.generate();
        clipboard.clear(); // An earlier passphrase must not be pasted in place of the new one.
        confirmationField.clear();
        passphraseField.setText(passphrase); // Ends the display of an earlier passphrase, like every edit.
        showGenerated(passphrase);
        changeListener.run();
    }

    @FXML
    private void copyGenerated() {
        clipboard.copy(generatedPassphrase.getText());
        notice.setText(COPY_NOTICE);
    }

    /**
     * Displays a generated passphrase in place of the confirmation, or restores the confirmation if the text is empty.
     */
    private void showGenerated(String passphrase) {
        generatedPassphrase.setText(passphrase);
        generatedView.setVisible(!passphrase.isEmpty());
        confirmationField.setVisible(passphrase.isEmpty());
        saved.setSelected(false);
        notice.setText(DISPLAY_NOTICE);
    }

    private void rateStrength() {
        try (var passphrase = passphraseField.copyPassphrase()) {
            if (passphrase.isEmpty() || passphrase.length() > PassphrasePolicy.MAXIMUM_LENGTH) {
                strengthMeter.clear();
            } else {
                strengthMeter.show(PassphraseStrengthEstimator.estimate(passphrase));
            }
        }
    }

    private Optional<String> generatedBlocker() {
        return saved.isSelected()
                ? Optional.empty()
                : Optional.of("Save the generated passphrase, then confirm that you did.");
    }

    private Optional<String> enteredBlocker() {
        try (var passphrase = passphraseField.copyPassphrase();
             var confirmation = confirmationField.copyPassphrase()) {
            return PassphrasePolicy.problemOf(passphrase)
                    .map(NewPassphraseController::explain)
                    .or(() -> passphrase.matches(confirmation)
                            ? Optional.empty()
                            : Optional.of("Repeat the same passphrase to confirm it."));
        }
    }

    private static String explain(PassphraseProblem problem) {
        return switch (problem) {
            case TOO_SHORT -> "Enter a passphrase of at least " + PassphrasePolicy.MINIMUM_LENGTH + " characters.";
            case TOO_LONG -> "Shorten the passphrase to at most " + PassphrasePolicy.MAXIMUM_LENGTH + " characters.";
            case PREDICTABLE -> "This passphrase is too easy to guess. Avoid repetitions, sequences, and common words.";
        };
    }
}
