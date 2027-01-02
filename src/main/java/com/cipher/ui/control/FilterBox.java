package com.cipher.ui.control;

import java.util.function.Function;
import javafx.scene.control.ComboBox;
import javafx.scene.control.ListCell;
import javafx.util.StringConverter;

/**
 * Lets the user limit a list to one value, or show all of them.
 *
 * @param <T> the type of the values
 */
public final class FilterBox<T> extends ComboBox<T> {

    /**
     * Creates a filter that accepts every value. The FXML loader calls this constructor.
     */
    public FilterBox() {
        setButtonCell(new FilterCell<>(this));
        setCellFactory(_ -> new FilterCell<>(this));
    }

    /**
     * Sets the choices.
     *
     * @param values   the values to choose from
     * @param allLabel the label of the first choice, which accepts every value
     * @param label    the label of a value
     */
    public void offer(T[] values, String allLabel, Function<T, String> label) {
        setConverter(new StringConverter<>() {
            @Override
            public String toString(T value) {
                return value == null ? allLabel : label.apply(value);
            }

            @Override
            public T fromString(String text) {
                throw new UnsupportedOperationException("The filter is not editable");
            }
        });
        getItems().setAll(values);
        getItems().addFirst(null);
    }

    /**
     * Returns whether the current choice includes a value.
     *
     * @param value the value
     * @return {@code true} if all values are shown, or if this one was chosen
     */
    public boolean accepts(T value) {
        return getValue() == null || getValue().equals(value);
    }

    /**
     * Shows the label for {@code null}, which JavaFX would otherwise render as an empty cell.
     */
    private static final class FilterCell<T> extends ListCell<T> {

        private final FilterBox<T> filter;

        private FilterCell(FilterBox<T> filter) {
            this.filter = filter;
        }

        @Override
        protected void updateItem(T item, boolean empty) {
            super.updateItem(item, empty);
            setText(empty && getIndex() > 0 ? "" : filter.getConverter().toString(item));
        }
    }
}
