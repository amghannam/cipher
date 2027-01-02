package com.cipher.ui.control;

import javafx.scene.control.ButtonBase;
import javafx.scene.control.ContentDisplay;
import javafx.scene.control.TextField;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

/**
 * A text input with a button at its end.
 */
public abstract sealed class InputField extends VBox permits DirectoryField, PassphraseField {

    private final TextField input;

    /**
     * Arranges the input and its button in a row.
     *
     * @param input  the text input
     * @param button the button, whose appearance and accessible text the subclass defines
     */
    InputField(TextField input, ButtonBase button) {
        this.input = input;
        HBox.setHgrow(input, Priority.ALWAYS);
        var row = new HBox(input, button);
        row.getStyleClass().add("input-group");
        getChildren().add(row);
    }

    /**
     * Returns the hint shown while the field is empty.
     *
     * @return the prompt text
     */
    public final String getPromptText() {
        return input.getPromptText();
    }

    /**
     * Sets the hint shown while the field is empty, which also serves as the accessible name.
     *
     * @param text the prompt text
     */
    public final void setPromptText(String text) {
        input.setPromptText(text);
        input.setAccessibleText(text);
    }

    /**
     * Gives a button a symbol instead of a text.
     *
     * @param button the button
     * @param icon   the symbol
     * @param help   the explanation in the tooltip
     */
    static void showIcon(ButtonBase button, Icon icon, String help) {
        button.setGraphic(icon);
        button.setContentDisplay(ContentDisplay.GRAPHIC_ONLY);
        button.getStyleClass().add("icon-button");
        button.setTooltip(new Tooltip(help));
    }
}
