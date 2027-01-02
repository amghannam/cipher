package com.cipher.ui;

import java.util.Comparator;
import java.util.function.Function;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.scene.control.TableColumn;

/**
 * Connects table columns to rows.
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

    /**
     * Sets the text that a column shows, and the order for sorting. Sorting the texts themselves would put 10 MB before
     * 2 KB, for example.
     *
     * @param <R>    the type of the rows
     * @param column the column
     * @param text   the function that returns the text for a row
     * @param order  the order of the rows
     */
    static <R> void show(TableColumn<R, R> column, Function<R, String> text, Comparator<? super R> order) {
        show(column, Function.identity());
        column.setCellFactory(_ -> new TextCell<>(text));
        column.setComparator(order::compare);
    }
}
