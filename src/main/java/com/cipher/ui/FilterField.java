package com.cipher.ui;

import javafx.scene.control.TextField;
import javafx.scene.input.KeyEvent;

/**
 * The input for filtering a table by name.
 */
public final class FilterField extends TextField {

    private static final String PURPOSE = "Filter by name";

    /**
     * Creates an empty field. The FXML loader calls this constructor.
     */
    public FilterField() {
        setPromptText(PURPOSE);
        setAccessibleText(PURPOSE);
    }

    /**
     * Lets the Enter key move on to the first match.
     *
     * @param table the filtered table
     */
    void leadTo(EntryTable<?> table) {
        setOnAction(event -> {
            event.consume();
            table.focusFirst();
        });
    }

    /**
     * Lets the user filter by typing while a table has the focus.
     *
     * @param table the filtered table
     */
    void followTypingIn(EntryTable<?> table) {
        table.addEventHandler(KeyEvent.KEY_TYPED, this::continueTyping);
    }

    private void continueTyping(KeyEvent event) {
        String typed = event.getCharacter();
        boolean printable = !typed.isBlank() && !Character.isISOControl(typed.charAt(0));
        if (printable && !event.isShortcutDown() && !event.isAltDown()) {
            requestFocus();
            appendText(typed);
            event.consume();
        }
    }
}
