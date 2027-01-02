package com.cipher.ui;

import com.cipher.ui.control.Icon;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;
import javafx.beans.binding.Bindings;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.collections.transformation.SortedList;
import javafx.scene.Node;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.input.MouseButton;

/**
 * Lists files and folders. Folders always come first, whichever column determines the order.
 *
 * @param <E> the type of the entries
 */
public final class EntryTable<E extends TableEntry> extends TableView<E> {

    private static final Comparator<TableEntry> BY_NAME =
            Comparator.comparing(TableEntry::name, String.CASE_INSENSITIVE_ORDER);
    private static final double NAME_WIDTH = 330;
    private static final double DETAIL_WIDTH = 120;

    private final ObservableList<E> entries = FXCollections.observableArrayList();
    private final FilteredList<E> matches = new FilteredList<>(entries);
    private Consumer<E> activationHandler = _ -> {
    };

    /**
     * Creates an empty table.
     */
    public EntryTable() {
        TableColumn<E, E> name = createColumn("NAME", E::name, BY_NAME);
        name.setCellFactory(_ -> new NameCell<>());
        name.setPrefWidth(NAME_WIDTH);
        TableColumn<E, E> modified = createColumn("MODIFIED",
                entry -> DisplayFormat.timestamp(entry.modified()), Comparator.comparing(E::modified));
        TableColumn<E, E> size = createColumn("SIZE",
                entry -> entry.folder() ? "" : DisplayFormat.bytes(entry.size()),
                Comparator.comparingLong(E::size));
        size.getStyleClass().add("numeric");

        var sorted = new SortedList<E>(matches);
        sorted.comparatorProperty().bind(Bindings.createObjectBinding(this::foldersFirst, comparatorProperty()));
        setSortPolicy(_ -> true); // The binding above already applies the order that the user selected.
        setItems(sorted);
        getColumns().setAll(List.of(name, modified, size));
        setColumnResizePolicy(CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        setRowFactory(_ -> createRow());
    }

    /**
     * Sets the action for a double-click on an entry.
     *
     * @param handler the receiver of the entry
     */
    void setOnActivated(Consumer<E> handler) {
        activationHandler = handler;
    }

    /**
     * Replaces the contents.
     *
     * @param contents the entries
     */
    void show(List<E> contents) {
        getSelectionModel().clearSelection();
        entries.setAll(contents);
        scrollTo(0);
    }

    /**
     * Limits the visible entries and clears the selection, so that nothing invisible stays selected.
     *
     * @param text      the text that names must contain, regardless of letter case
     * @param condition a further condition for visible entries
     */
    void filterByName(String text, Predicate<E> condition) {
        var wanted = text.strip().toLowerCase(Locale.ROOT);
        getSelectionModel().clearSelection();
        matches.setPredicate(entry -> condition.test(entry) && entry.name().toLowerCase(Locale.ROOT).contains(wanted));
    }

    /**
     * Moves the keyboard focus here and selects the first visible entry.
     */
    void focusFirst() {
        requestFocus();
        getSelectionModel().selectFirst();
    }

    /**
     * Returns the selected entries.
     *
     * @return the entries in display order
     */
    List<E> selectedEntries() {
        return getSelectionModel().getSelectedItems().stream().filter(Objects::nonNull).toList();
    }

    private Comparator<E> foldersFirst() {
        Comparator<E> order = Comparator.comparing(E::folder, Comparator.reverseOrder());
        return order.thenComparing(getComparator() == null ? BY_NAME : getComparator());
    }

    private TableRow<E> createRow() {
        var row = new TableRow<E>();
        row.setOnMouseClicked(event -> {
            if (row.isEmpty()) {
                getSelectionModel().clearSelection();
            } else if (event.getButton() == MouseButton.PRIMARY && event.getClickCount() == 2) {
                activationHandler.accept(row.getItem());
            }
        });
        return row;
    }

    private TableColumn<E, E> createColumn(
            String title, Function<E, String> text, Comparator<? super E> order) {
        var column = new TableColumn<E, E>(title);
        TableColumns.show(column, Function.identity());
        column.setCellFactory(_ -> new TextCell<>(text));
        column.setComparator(order::compare);
        column.setPrefWidth(DETAIL_WIDTH);
        return column;
    }

    /**
     * Shows one detail of an entry.
     */
    private static class TextCell<E extends TableEntry> extends TableCell<E, E> {

        private final Function<E, String> text;

        TextCell(Function<E, String> text) {
            this.text = text;
        }

        @Override
        protected void updateItem(E entry, boolean empty) {
            super.updateItem(entry, empty);
            boolean present = !empty && entry != null;
            setText(present ? text.apply(entry) : null);
            setGraphic(present ? graphicFor(entry) : null);
        }

        /**
         * Returns what precedes the text, which is nothing by default.
         */
        Node graphicFor(E entry) {
            return null;
        }
    }

    /**
     * Shows the name behind a symbol that tells folders from files.
     */
    private static final class NameCell<E extends TableEntry> extends TextCell<E> {

        private final Icon symbol = new Icon("file");

        NameCell() {
            super(E::name);
        }

        @Override
        Node graphicFor(E entry) {
            symbol.show(entry.folder() ? "folder" : "file");
            return symbol;
        }
    }
}
