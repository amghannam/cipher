package com.cipher.ui;

import com.cipher.service.DefaultDestination;
import com.cipher.ui.control.DirectoryField;
import java.nio.file.Path;
import java.util.Optional;

/**
 * The destination folder of an operation: it suggests one, and checks the one that the user entered.
 */
final class DestinationInput {

    private final SuggestedText suggestion;
    private final CheckedFolder checked;
    private final LatestQuery defaults = new LatestQuery();

    /**
     * Connects a field that is still empty.
     *
     * @param field    the field
     * @param listener the callback for changes that can affect whether the operation can start
     */
    DestinationInput(DirectoryField field, Runnable listener) {
        suggestion = new SuggestedText(field.textProperty());
        checked = new CheckedFolder(field, listener);
    }

    /**
     * Suggests the default destination, but never replaces text that the user has entered.
     *
     * @param preferred the folder from the settings, which may be empty
     * @param source    the item to process, or an empty value if there is none
     */
    void suggestFor(String preferred, Optional<Path> source) {
        defaults.discard();
        if (source.isEmpty()) {
            suggestion.suggest("");
            return;
        }

        defaults.run(() -> DefaultDestination.forSource(preferred, source.get()),
                folder -> suggestion.suggest(folder),
                _ -> suggestion.suggest(""));
    }

    /**
     * Discards what the user entered in favor of the latest suggestion.
     */
    void restoreSuggestion() {
        suggestion.restore();
    }

    /**
     * Empties the field and forgets the latest suggestion.
     */
    void clear() {
        defaults.discard();
        suggestion.clear();
    }

    /**
     * Returns the folder of a complete input.
     *
     * @return the folder
     */
    Path folder() {
        return checked.folder().orElseThrow();
    }

    /**
     * Explains why there is no usable destination yet.
     *
     * @return the reason, or an empty result if the folder can be used
     */
    Optional<String> blocker() {
        if (checked.isChecking()) {
            return Optional.of("Checking the destination folder.");
        }

        return checked.folder().isPresent()
                ? Optional.empty()
                : Optional.of("Select an existing destination folder.");
    }

    /**
     * Checks the folder again before an operation starts.
     *
     * @param next the action after the check
     */
    void recheck(Runnable next) {
        checked.recheck(next);
    }
}
