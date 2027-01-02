package com.cipher.ui;

import com.cipher.operation.ActivityHistory;
import com.cipher.operation.ActivityRecord;
import com.cipher.operation.ActivityRecord.Totals;
import com.cipher.operation.OperationStatus;
import com.cipher.operation.OperationType;
import com.cipher.ui.control.FilterBox;
import com.cipher.ui.control.StatusLabel;
import com.cipher.ui.control.Tone;
import java.util.Comparator;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.ContentDisplay;
import javafx.scene.control.Label;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;

/**
 * Controls the Activity screen.
 */
public final class ActivityController {

    private final InterfaceContext context;
    private final ActivityHistory history;

    @FXML
    private FilterBox<OperationType> typeFilter;
    @FXML
    private FilterBox<OperationStatus> statusFilter;
    @FXML
    private Button clearButton;
    @FXML
    private TableView<ActivityRecord> table;
    @FXML
    private TableColumn<ActivityRecord, ActivityRecord> timestampColumn;
    @FXML
    private TableColumn<ActivityRecord, String> operationColumn;
    @FXML
    private TableColumn<ActivityRecord, ActivityRecord> itemsColumn;
    @FXML
    private TableColumn<ActivityRecord, ActivityRecord> sizeColumn;
    @FXML
    private TableColumn<ActivityRecord, ActivityRecord> durationColumn;
    @FXML
    private TableColumn<ActivityRecord, OperationStatus> statusColumn;
    @FXML
    private Label details;

    /**
     * Creates the controller.
     *
     * @param context the shared collaborators
     * @param history the operations of the session
     */
    public ActivityController(InterfaceContext context, ActivityHistory history) {
        this.context = context;
        this.history = history;
    }

    @FXML
    private void initialize() {
        prepareColumns();
        typeFilter.offer(OperationType.values(), "All operations", OperationType::displayName);
        typeFilter.valueProperty().subscribe(() -> refresh());
        statusFilter.offer(OperationStatus.values(), "All statuses", OperationStatus::displayName);
        statusFilter.valueProperty().subscribe(() -> refresh());
        table.getSelectionModel().selectedItemProperty().subscribe(this::showDetails);
        history.addListener(this::refresh);
        refresh();
    }

    @FXML
    private void clearHistory() {
        if (context.dialogs().confirmIfEnabled(
                context.settings().current().confirmations().clearActivity(),
                "Clear the activity history?",
                "All finished operations are removed from this list.",
                "Clear history")) {
            history.clearFinished();
        }
    }

    private void prepareColumns() {
        TableColumns.show(timestampColumn, entry -> DisplayFormat.timestamp(entry.startedAt()),
                Comparator.comparing(ActivityRecord::startedAt));
        TableColumns.show(operationColumn, entry -> entry.type().displayName());
        TableColumns.show(itemsColumn, entry -> DisplayFormat.orUnknown(
                        entry.completedTotals(), totals -> DisplayFormat.number(totals.itemCount())),
                Comparator.comparing(entry -> entry.completedTotals().map(Totals::itemCount).orElse(-1)));
        TableColumns.show(sizeColumn, entry -> DisplayFormat.orUnknown(
                        entry.completedTotals(), totals -> DisplayFormat.bytes(totals.processedBytes())),
                Comparator.comparing(entry -> entry.completedTotals().map(Totals::processedBytes).orElse(-1L)));
        TableColumns.show(durationColumn, entry -> entry.status().isTerminal()
                        ? DisplayFormat.duration(entry.duration()) : DisplayFormat.UNKNOWN,
                Comparator.comparing(ActivityRecord::duration));
        TableColumns.show(statusColumn, ActivityRecord::status);
        statusColumn.setCellFactory(_ -> new StatusCell());
    }

    private void refresh() {
        ActivityRecord selected = table.getSelectionModel().getSelectedItem();
        table.getItems().setAll(history.records().stream().filter(this::matchesFilters).toList());
        table.sort(); // Keeps the order that the user selected.
        if (selected != null) {
            select(selected.id());
        }

        clearButton.setDisable(history.records().stream().noneMatch(entry -> entry.status().isTerminal()));
    }

    private void select(long id) {
        table.getItems().stream()
                .filter(entry -> entry.id() == id)
                .findFirst()
                .ifPresent(table.getSelectionModel()::select);
    }

    private boolean matchesFilters(ActivityRecord entry) {
        return typeFilter.accepts(entry.type()) && statusFilter.accepts(entry.status());
    }

    private void showDetails(ActivityRecord entry) {
        if (entry == null) {
            details.setText("Select an operation to see its details.");
            return;
        }

        var outcome = switch (entry.status()) {
            case PENDING -> "The operation is waiting to start.";
            case IN_PROGRESS -> "The operation is running.";
            case COMPLETED -> "The operation completed successfully.";
            case FAILED -> entry.failure().orElseThrow();
            case CANCELLED -> "The operation was cancelled before it finished.";
        };
        details.setText(entry.type().displayName() + " #" + entry.id() + "   " + outcome);
    }

    private static final class StatusCell extends TableCell<ActivityRecord, OperationStatus> {

        private final StatusLabel label = new StatusLabel();

        private StatusCell() {
            setContentDisplay(ContentDisplay.GRAPHIC_ONLY);
        }

        @Override
        protected void updateItem(OperationStatus status, boolean empty) {
            super.updateItem(status, empty);
            setGraphic(empty || status == null ? null : label);

            if (!empty && status != null) {
                label.show(toneOf(status), status.displayName());
            }
        }

        private static Tone toneOf(OperationStatus status) {
            return switch (status) {
                case PENDING -> Tone.NEUTRAL;
                case IN_PROGRESS -> Tone.ACTIVE;
                case COMPLETED -> Tone.SUCCESS;
                case FAILED -> Tone.ERROR;
                case CANCELLED -> Tone.WARNING;
            };
        }
    }
}
