package com.cipher.ui;

import com.cipher.service.PathText;
import com.cipher.ui.control.DirectoryField;
import java.nio.file.Path;
import java.util.Optional;

/**
 * Checks in the background whether a field contains an existing folder. An unreachable network folder can take seconds
 * to answer, which would otherwise freeze the window.
 */
final class CheckedFolder {

    private final DirectoryField field;
    private final Runnable listener;
    private final LatestQuery checks = new LatestQuery();
    private Optional<Path> folder = Optional.empty();
    private boolean checking;

    /**
     * Follows the text of a field.
     *
     * @param field    the field
     * @param listener the callback for the start and the end of every check
     */
    CheckedFolder(DirectoryField field, Runnable listener) {
        this.field = field;
        this.listener = listener;
        field.textProperty().addListener(_ -> check());
    }

    /**
     * Returns whether the result for the current text is still unknown.
     *
     * @return {@code true} during a check
     */
    boolean isChecking() {
        return checking;
    }

    /**
     * Returns whether the field contains no text.
     *
     * @return {@code true} if there is nothing to check
     */
    boolean isBlank() {
        return field.textProperty().get().isBlank();
    }

    /**
     * Returns the folder according to the latest check.
     *
     * @return the folder, or an empty result if it does not exist or is still being checked
     */
    Optional<Path> folder() {
        return folder;
    }

    /**
     * Checks the folder again, because it can disappear at any time.
     *
     * @param next the action after the check, which is skipped if the text changes in the meantime
     */
    void recheck(Runnable next) {
        var text = field.textProperty().get();
        if (text.isBlank()) {
            checks.discard();
            finish(Optional.empty());
            next.run();
            return;
        }

        folder = Optional.empty();
        checking = true;
        listener.run();
        checks.run(() -> PathText.existingDirectory(text), found -> {
            finish(found);
            next.run();
        }, _ -> finish(Optional.empty()));
    }

    private void check() {
        recheck(() -> {
        });
    }

    private void finish(Optional<Path> found) {
        folder = found;
        checking = false;
        listener.run();
    }
}
