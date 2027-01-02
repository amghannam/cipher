package com.cipher.ui;

import java.nio.file.Path;
import java.util.Optional;
import javafx.beans.property.StringProperty;

/**
 * Fills a text input with suggestions without overwriting what the user entered.
 */
final class SuggestedText {

    private final StringProperty text;
    private String suggestion = "";

    /**
     * Creates suggestions for an input that is still empty.
     *
     * @param text the text of the input
     */
    SuggestedText(StringProperty text) {
        this.text = text;
    }

    /**
     * Replaces the previous suggestion. The input keeps its text if the user has changed it.
     *
     * @param newSuggestion the suggestion, or an empty string if there is none
     */
    void suggest(String newSuggestion) {
        if (text.get().equals(suggestion)) {
            text.set(newSuggestion);
        }

        suggestion = newSuggestion;
    }

    /**
     * Replaces the previous suggestion with a path.
     *
     * @param path the suggestion, or an empty value if there is none
     */
    void suggest(Optional<Path> path) {
        suggest(path.map(Path::toString).orElse(""));
    }

    /**
     * Discards what the user entered in favor of the latest suggestion.
     */
    void restore() {
        text.set(suggestion);
    }

    /**
     * Empties the input and forgets the latest suggestion.
     */
    void clear() {
        suggestion = "";
        restore();
    }
}
