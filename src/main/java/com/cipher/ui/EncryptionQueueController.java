package com.cipher.ui;

import com.cipher.service.SourceScanner;
import com.cipher.ui.control.DropZone;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import javafx.beans.binding.Bindings;
import javafx.fxml.FXML;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.SelectionMode;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.control.Tooltip;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;

/**
 * Controls the selection of files and directories to encrypt.
 */
public final class EncryptionQueueController {

    private final InterfaceContext context;
    private final MeasuredQueue queue;
    private Runnable changeListener = () -> {
    };

    @FXML
    private Node root;
    @FXML
    private DropZone dropZone;
    @FXML
    private Label title;
    @FXML
    private TableView<QueueRow> table;
    @FXML
    private TableColumn<QueueRow, QueueRow> nameColumn;
    @FXML
    private TableColumn<QueueRow, QueueRow> contentsColumn;
    @FXML
    private TableColumn<QueueRow, QueueRow> sizeColumn;
    @FXML
    private Button removeButton;
    @FXML
    private Button clearButton;
    @FXML
    private Label totals;
    @FXML
    private Label notice;

    /**
     * Creates the controller.
     *
     * @param context the shared collaborators
     * @param scanner the scanner that measures queued items
     */
    public EncryptionQueueController(InterfaceContext context, SourceScanner scanner) {
        this.context = context;
        this.queue = new MeasuredQueue(scanner, this::refresh);
    }

    /**
     * Returns the selected paths.
     *
     * @return the paths in queue order
     */
    public List<Path> paths() {
        return queue.rows().stream().map(row -> row.item().path()).toList();
    }

    /**
     * Explains why the queue cannot be encrypted yet.
     *
     * @return the reason, or an empty result if the queue is ready
     */
    public Optional<String> blocker() {
        if (table.getItems().isEmpty()) {
            return Optional.of("Add files or folders to continue.");
        }

        if (table.getItems().stream().anyMatch(row -> row.failure().isPresent())) {
            return Optional.of("Remove the items that cannot be encrypted.");
        }

        return table.getItems().stream().anyMatch(QueueRow::isMeasuring)
                ? Optional.of("Measuring the selected items.")
                : Optional.empty();
    }

    /**
     * Sets the callback for changes to the queue or its measurements.
     *
     * @param listener the callback
     */
    public void setOnChanged(Runnable listener) {
        changeListener = listener;
    }

    /**
     * Adds files and directories, and measures them in the background.
     *
     * @param paths the items to add
     */
    public void add(List<Path> paths) {
        int alreadyCovered = queue.add(paths);
        showRows();

        if (alreadyCovered > 0) {
            showNotice(DisplayFormat.count(alreadyCovered, "item") + " already in the queue");
        }
    }

    /**
     * Removes all items without asking.
     */
    public void clear() {
        queue.clear();
        showRows();
    }

    @FXML
    private void initialize() {
        TableColumns.show(nameColumn, row -> row.item().name(), QueueRow.BY_NAME);
        TableColumns.show(contentsColumn, QueueRow::contentsText, QueueRow.BY_FILES);
        TableColumns.show(sizeColumn, QueueRow::sizeText, QueueRow.BY_SIZE);
        table.getSelectionModel().setSelectionMode(SelectionMode.MULTIPLE);
        table.setRowFactory(_ -> new QueueTableRow());
        removeButton.disableProperty().bind(Bindings.isEmpty(table.getSelectionModel().getSelectedItems()));
        table.addEventHandler(KeyEvent.KEY_PRESSED, this::handleKey);
        dropZone.setOnPathsDropped(this::add);
        root.disableProperty().bind(context.operations().busyProperty());
        showRows();
    }

    @FXML
    private void addFiles() {
        List<Path> files = context.dialogs().selectFiles();
        if (!files.isEmpty()) {
            add(files);
        }
    }

    @FXML
    private void addFolder() {
        context.dialogs().selectFolder(Optional.empty()).ifPresent(folder -> add(List.of(folder)));
    }

    @FXML
    private void removeSelected() {
        queue.remove(table.getSelectionModel().getSelectedItems().stream().map(QueueRow::item).toList());
        showRows();
    }

    @FXML
    private void confirmClear() {
        if (context.dialogs().confirmIfEnabled(
                context.settings().current().confirmations().clearQueue(),
                "Clear the encryption queue?",
                "The files themselves are not affected.",
                "Clear queue")) {
            clear();
        }
    }

    private void showRows() {
        table.getItems().setAll(queue.rows());
        showNotice("");
        refresh();
    }

    private void refresh() {
        QueueRow.Totals measured = queue.totals();
        showTotals(measured);
        showSpecialItems(measured.skippedLinks());
        table.sort(); // Keeps the order that the user selected, now that sizes may have changed.
        table.refresh();
        clearButton.setDisable(table.getItems().isEmpty());
        changeListener.run();
    }

    private void showTotals(QueueRow.Totals measured) {
        int count = table.getItems().size();
        title.setText(String.format(
                "ENCRYPTION QUEUE / %02d %s", count, DisplayFormat.plural(count, "item").toUpperCase(Locale.ROOT)));
        totals.setText("Total input   " + DisplayFormat.bytes(measured.bytes()) + " in "
                + DisplayFormat.count(measured.files(), "file"));
    }

    /**
     * Points out items that are not encrypted like ordinary files.
     */
    private void showSpecialItems(int skippedLinks) {
        long containers = table.getItems().stream().filter(row -> row.item().isContainer()).count();
        if (skippedLinks > 0) {
            showNotice(DisplayFormat.count(skippedLinks, "link") + " will be left out");
        } else if (containers > 0) {
            showNotice(DisplayFormat.count(containers, "container") + " will be encrypted again");
        }
    }

    private void showNotice(String text) {
        notice.setText(text);
    }

    private void handleKey(KeyEvent event) {
        if (event.getCode() == KeyCode.DELETE && !table.getSelectionModel().isEmpty()) {
            removeSelected();
            event.consume();
        }
    }

    /**
     * Explains in a tooltip where an item is located and why it may be unavailable.
     */
    private static final class QueueTableRow extends TableRow<QueueRow> {

        private static final String UNAVAILABLE_STYLE = "unavailable";

        @Override
        protected void updateItem(QueueRow row, boolean empty) {
            super.updateItem(row, empty);
            getStyleClass().remove(UNAVAILABLE_STYLE);

            if (empty || row == null) {
                setTooltip(null);
                return;
            }

            setTooltip(new Tooltip(describe(row)));
            if (row.failure().isPresent()) {
                getStyleClass().add(UNAVAILABLE_STYLE);
            }
        }

        private static String describe(QueueRow row) {
            var location = row.item().path().toString();
            return row.failure()
                    .map(reason -> reason.summary() + " " + reason.advice() + "\n" + reason.path().orElse(location))
                    .orElse(location);
        }
    }
}
