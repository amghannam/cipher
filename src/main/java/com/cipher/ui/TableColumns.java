package com.cipher.ui;

import java.util.function.Function;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.scene.control.TableColumn;

/**
 * Connects table columns to rows that do not change.
 */
final class TableColumns {

    private TableColumns() {
        // Prevents instantiation because the columns themselves hold the state.
    }

    /**
     * Sets what a column shows.
     *
     * @param <R>    the type of the rows
     * @param <T>    the type of the values
     * @param column the column
     * @param value  the function that returns the value of a row
     */
    static <R, T> void show(TableColumn<R, T> column, Function<R, T> value) {
        column.setCellValueFactory(features -> new ReadOnlyObjectWrapper<>(value.apply(features.getValue())));
    }
}
