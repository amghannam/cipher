package com.cipher.ui;

import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import org.junit.jupiter.api.Test;


import static org.junit.jupiter.api.Assertions.assertEquals;

class SuggestedTextTest {

    private final StringProperty text = new SimpleStringProperty("");
    private final SuggestedText suggested = new SuggestedText(text);

    @Test
    void untouchedInputFollowsSuggestions() {
        suggested.suggest("first");
        suggested.suggest("second");

        assertEquals("second", text.get());
    }

    @Test
    void enteredTextIsKeptUntilRestored() {
        suggested.suggest("first");
        text.set("entered");

        suggested.suggest("second");
        assertEquals("entered", text.get());

        suggested.restore();
        assertEquals("second", text.get());
    }

    @Test
    void clearedInputAcceptsSuggestionsAgain() {
        suggested.suggest("first");
        text.set("entered");

        suggested.clear();
        assertEquals("", text.get());

        suggested.suggest("second");
        assertEquals("second", text.get());
    }
}
