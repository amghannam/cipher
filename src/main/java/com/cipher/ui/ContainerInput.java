package com.cipher.ui;

import com.cipher.crypto.Passphrase;
import com.cipher.ui.control.PassphraseField;
import java.nio.file.Path;
import java.util.Optional;

/**
 * The input that every operation on an existing container needs: the container and its passphrase.
 *
 * @param selection  the selected container
 * @param passphrase the entered passphrase
 */
record ContainerInput(ContainerSelectionController selection, PassphraseField passphrase) {

    /**
     * Keeps a form up to date with the passphrase, and lets the Enter key start the operation.
     *
     * @param form    the form that contains this input
     * @param actions the buttons of the form
     */
    void connect(OperationForm form, OperationActions actions) {
        passphrase.addEditListener(_ -> form.refresh());
        passphrase.setOnSubmit(actions::start);
    }

    /**
     * Explains why the input is incomplete.
     *
     * @return the reason, or an empty result if the input is complete
     */
    Optional<String> blocker() {
        if (selection.validContainer().isEmpty()) {
            return Optional.of("Select a valid container to continue.");
        }

        return passphrase.isEmpty() ? Optional.of("Enter the passphrase of this container.") : Optional.empty();
    }

    /**
     * Returns the container of a complete input.
     *
     * @return the container
     */
    Path container() {
        return selection.validContainer().orElseThrow();
    }

    /**
     * Checks whether a container is still the selected one. The selection can change while an operation runs, because
     * files are examined in the background.
     *
     * @param container the container
     * @return {@code true} if it is selected and valid
     */
    boolean isSelected(Path container) {
        return selection.validContainer().filter(container::equals).isPresent();
    }

    /**
     * Copies the entered passphrase.
     *
     * @return the passphrase, which the caller must close
     */
    Passphrase copyPassphrase() {
        return passphrase.copyPassphrase();
    }

    /**
     * Deselects the container and empties the passphrase.
     */
    void clear() {
        selection.clear();
        passphrase.clear();
    }
}
