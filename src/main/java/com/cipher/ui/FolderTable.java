package com.cipher.ui;

import javafx.beans.binding.Bindings;
import javafx.beans.property.SimpleObjectProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.collections.transformation.SortedList;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.input.MouseButton;
import javafx.scene.layout.Region;

import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;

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

        SortedList<FolderEntry> sorted = new SortedList<>(matches);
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
        TableRow<FolderEntry> row = new TableRow<>();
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
        TableColumn<FolderEntry, FolderEntry> column = new TableColumn<>(title);
        column.setCellValueFactory(features -> new SimpleObjectProperty<>(features.getValue()));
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
            setText(empty || entry == null ? null : text.apply(entry));
        }
    }

    /**
     * Shows the name behind a symbol that tells folders from files.
     */
    private static final class NameCell extends TextCell {

        private final Region symbol = new Region();

        NameCell() {
            super(FolderEntry::name);
        }

        @Override
        protected void updateItem(FolderEntry entry, boolean empty) {
            super.updateItem(entry, empty);
            if (empty || entry == null) {
                setGraphic(null);
                return;
            }

            symbol.getStyleClass().setAll("icon", entry.folder() ? "icon-folder" : "icon-file");
            setGraphic(symbol);
        }
    }
}
