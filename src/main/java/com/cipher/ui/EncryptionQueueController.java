package com.cipher.ui;

import com.cipher.operation.FailureDescription;
import com.cipher.service.EncryptionQueue;
import com.cipher.service.QueueItem;
import com.cipher.service.SourceScanner;
import com.cipher.ui.control.DropZone;
import javafx.beans.property.ReadOnlyStringWrapper;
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

import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Controls the selection of files and directories to encrypt.
 */
public final class EncryptionQueueController {

    private final InterfaceContext context;
    private final SourceScanner scanner;
    private final EncryptionQueue queue = new EncryptionQueue();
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
    private TableColumn<QueueRow, String> nameColumn;
    @FXML
    private TableColumn<QueueRow, String> contentsColumn;
    @FXML
    private TableColumn<QueueRow, String> sizeColumn;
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
        this.scanner = scanner;
    }

    /**
     * Returns the selected paths.
     *
     * @return the paths in queue order
     */
    public List<Path> paths() {
        return queue.items().stream().map(QueueItem::path).toList();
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
        synchronize();

        if (alreadyCovered > 0) {
            showNotice(DisplayFormat.count(alreadyCovered, "item") + " already in the queue");
        }
    }

    /**
     * Removes all items without asking.
     */
    public void clear() {
        queue.clear();
        synchronize();
    }

    @FXML
    private void initialize() {
        showAs(nameColumn, row -> row.item().name());
        showAs(contentsColumn, QueueRow::contentsText);
        showAs(sizeColumn, QueueRow::sizeText);
        table.getSelectionModel().setSelectionMode(SelectionMode.MULTIPLE);
        table.setRowFactory(_ -> new QueueTableRow());
        table.getSelectionModel().selectedItemProperty().subscribe(() -> updateActions());
        table.addEventHandler(KeyEvent.KEY_PRESSED, this::handleKey);
        dropZone.setOnPathsDropped(this::add);
        context.operations().activeProperty().subscribe(active -> root.setDisable(active != null));
        synchronize();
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
        synchronize();
    }

    @FXML
    private void confirmClear() {
        boolean mustConfirm = context.settings().current().confirmations().clearQueue();
        if (!mustConfirm || context.dialogs().confirm(
                "Clear the encryption queue?", "The files themselves are not affected.", "Clear queue")) {
            clear();
        }
    }

    /**
     * Rebuilds the rows from the queue and keeps the measurements of items that are still present.
     */
    private void synchronize() {
        Map<QueueItem, QueueRow> existing =
                table.getItems().stream().collect(Collectors.toMap(QueueRow::item, Function.identity()));
        List<QueueRow> rows = queue.items().stream()
                .map(item -> existing.containsKey(item) ? existing.get(item) : new QueueRow(item))
                .toList();
        table.getItems().stream().filter(row -> !rows.contains(row)).forEach(row -> row.measurement().cancel());
        table.getItems().setAll(rows);
        rows.stream().filter(row -> !existing.containsValue(row)).forEach(this::measure);
        showNotice("");
        refresh();
    }

    private void measure(QueueRow row) {
        BackgroundTasks.run(
                () -> scanner.scan(List.of(row.item().path()), row.measurement()),
                tree -> {
                    row.complete(tree);
                    refresh();
                },
                failure -> {
                    row.fail(failure);
                    refresh();
                });
    }

    private void refresh() {
        List<QueueRow.Totals> measured =
                table.getItems().stream().flatMap(row -> row.totals().stream()).toList();
        long bytes = measured.stream().mapToLong(QueueRow.Totals::bytes).sum();
        int files = measured.stream().mapToInt(QueueRow.Totals::files).sum();
        int links = measured.stream().mapToInt(QueueRow.Totals::skippedLinks).sum();

        int count = table.getItems().size();
        title.setText(String.format("ENCRYPTION QUEUE / %02d %s", count, count == 1 ? "ITEM" : "ITEMS"));
        totals.setText("Total input   " + DisplayFormat.bytes(bytes) + " in " + DisplayFormat.count(files, "file"));
        if (links > 0) {
            showNotice(DisplayFormat.count(links, "link") + " will be left out");
        }

        table.refresh();
        updateActions();
        changeListener.run();
    }

    private void updateActions() {
        removeButton.setDisable(table.getSelectionModel().isEmpty());
        clearButton.setDisable(table.getItems().isEmpty());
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

    private static void showAs(TableColumn<QueueRow, String> column, Function<QueueRow, String> value) {
        column.setCellValueFactory(features -> new ReadOnlyStringWrapper(value.apply(features.getValue())));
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

            Optional<FailureDescription> failure = row.failure();
            String location = row.item().path().toString();
            setTooltip(new Tooltip(failure
                    .map(reason -> reason.summary() + " " + reason.advice() + "\n" + reason.path().orElse(location))
                    .orElse(location)));
            if (failure.isPresent()) {
                getStyleClass().add(UNAVAILABLE_STYLE);
            }
        }
    }
}
