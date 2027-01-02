package com.cipher.ui;

import java.util.function.Function;
import javafx.scene.Node;
import javafx.scene.control.TableCell;

/**
 * Shows one detail of a row as text. Its column contains the whole row, and can therefore be sorted by more than the
 * text.
 *
 * @param <R> the type of the rows
 */
class TextCell<R> extends TableCell<R, R> {

    private final Function<R, String> text;

    /**
     * Creates an empty cell.
     *
     * @param text the function that returns the text for a row
     */
    TextCell(Function<R, String> text) {
        this.text = text;
    }

    @Override
    protected void updateItem(R row, boolean empty) {
        super.updateItem(row, empty);
        boolean present = !empty && row != null;
        setText(present ? text.apply(row) : null);
        setGraphic(present ? graphicFor(row) : null);
    }

    /**
     * Returns what precedes the text, which is nothing by default.
     *
     * @param row the row
     * @return the graphic, or {@code null}
     */
    Node graphicFor(R row) {
        return null;
    }
}
