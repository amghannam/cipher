package com.cipher.ui;

import com.cipher.ui.control.Icon;
import java.util.Comparator;
import java.util.List;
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
 * Lists the contents of a folder. Folders always come first, whichever column determines the order.
 */
public final class FolderTable extends TableView<FolderEntry> {

    private static final Comparator<FolderEntry> BY_NAME =
            Comparator.comparing(FolderEntry::name, String.CASE_INSENSITIVE_ORDER);
    private static final Comparator<FolderEntry> FOLDERS_FIRST =
            Comparator.comparing(FolderEntry::folder, Comparator.reverseOrder());
    private static final double NAME_WIDTH = 330;
    private static final double DETAIL_WIDTH = 120;

    private final ObservableList<FolderEntry> entries = FXCollections.observableArrayList();
    private final FilteredList<FolderEntry> matches = new FilteredList<>(entries);
    private Consumer<FolderEntry> activationHandler = _ -> {
    };

    /**
     * Creates an empty table.
     */
    public FolderTable() {
        TableColumn<FolderEntry, FolderEntry> name = createColumn("NAME", FolderEntry::name, BY_NAME);
        name.setCellFactory(_ -> new NameCell());
        name.setPrefWidth(NAME_WIDTH);
        TableColumn<FolderEntry, FolderEntry> modified = createColumn("MODIFIED",
                entry -> DisplayFormat.timestamp(entry.modified()), Comparator.comparing(FolderEntry::modified));
        TableColumn<FolderEntry, FolderEntry> size = createColumn("SIZE",
                entry -> entry.folder() ? "" : DisplayFormat.bytes(entry.size()),
                Comparator.comparingLong(FolderEntry::size));
        size.getStyleClass().add("numeric");

        var sorted = new SortedList<FolderEntry>(matches);
        sorted.comparatorProperty().bind(Bindings.createObjectBinding(
                () -> FOLDERS_FIRST.thenComparing(Objects.requireNonNullElse(getComparator(), BY_NAME)),
                comparatorProperty()));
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
    void setOnActivated(Consumer<FolderEntry> handler) {
        activationHandler = handler;
    }

    /**
     * Replaces the contents.
     *
     * @param contents the entries of a folder
     */
    void show(List<FolderEntry> contents) {
        getSelectionModel().clearSelection();
        entries.setAll(contents);
        scrollTo(0);
    }

    /**
     * Limits the visible entries and clears the selection, so that nothing invisible stays selected.
     *
     * @param filter the condition for visible entries
     */
    void filter(Predicate<FolderEntry> filter) {
        getSelectionModel().clearSelection();
        matches.setPredicate(filter);
    }

    /**
     * Returns the selected entries.
     *
     * @return the entries in display order
     */
    List<FolderEntry> selectedEntries() {
        return getSelectionModel().getSelectedItems().stream().filter(Objects::nonNull).toList();
    }

    private TableRow<FolderEntry> createRow() {
        var row = new TableRow<FolderEntry>();
        row.setOnMouseClicked(event -> {
            if (row.isEmpty()) {
                getSelectionModel().clearSelection();
            } else if (event.getButton() == MouseButton.PRIMARY && event.getClickCount() == 2) {
                activationHandler.accept(row.getItem());
            }
        });
        return row;
    }

    private static TableColumn<FolderEntry, FolderEntry> createColumn(
            String title, Function<FolderEntry, String> text, Comparator<FolderEntry> order) {
        var column = new TableColumn<FolderEntry, FolderEntry>(title);
        TableColumns.show(column, Function.identity());
        column.setCellFactory(_ -> new TextCell(text));
        column.setComparator(order);
        column.setPrefWidth(DETAIL_WIDTH);
        return column;
    }

    /**
     * Shows one detail of an entry.
     */
    private static class TextCell extends TableCell<FolderEntry, FolderEntry> {

        private final Function<FolderEntry, String> text;

        TextCell(Function<FolderEntry, String> text) {
            this.text = text;
        }

        @Override
        protected void updateItem(FolderEntry entry, boolean empty) {
            super.updateItem(entry, empty);
            boolean present = !empty && entry != null;
            setText(present ? text.apply(entry) : null);
            setGraphic(present ? graphicFor(entry) : null);
        }

        /**
         * Returns what precedes the text, which is nothing by default.
         */
        Node graphicFor(FolderEntry entry) {
            return null;
        }
    }

    /**
     * Shows the name behind a symbol that tells folders from files.
     */
    private static final class NameCell extends TextCell {

        private final Icon symbol = new Icon("file");

        NameCell() {
            super(FolderEntry::name);
        }

        @Override
        Node graphicFor(FolderEntry entry) {
            symbol.show(entry.folder() ? "folder" : "file");
            return symbol;
        }
    }
}
