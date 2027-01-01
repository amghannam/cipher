package com.cipher.ui;

import com.cipher.operation.ActivityHistory;
import com.cipher.operation.ActivityRecord;
import com.cipher.operation.OperationStatus;
import com.cipher.operation.OperationType;
import com.cipher.ui.control.StatusLabel;
import com.cipher.ui.control.Tone;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.ContentDisplay;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.util.StringConverter;

import java.util.List;
import java.util.Optional;
import java.util.function.Function;

/**
 * Controls the Activity screen.
 */
public final class ActivityController {

    private static final String UNKNOWN = "\u2014";

    private final InterfaceContext context;
    private final ActivityHistory history;

    @FXML
    private ComboBox<OperationType> typeFilter;
    @FXML
    private ComboBox<OperationStatus> statusFilter;
    @FXML
    private Button clearButton;
    @FXML
    private TableView<ActivityRecord> table;
    @FXML
    private TableColumn<ActivityRecord, String> timestampColumn;
    @FXML
    private TableColumn<ActivityRecord, String> operationColumn;
    @FXML
    private TableColumn<ActivityRecord, String> itemsColumn;
    @FXML
    private TableColumn<ActivityRecord, String> sizeColumn;
    @FXML
    private TableColumn<ActivityRecord, String> durationColumn;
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
        showAs(timestampColumn, entry -> DisplayFormat.timestamp(entry.startedAt()));
        showAs(operationColumn, entry -> entry.type().displayName());
        showAs(itemsColumn, entry -> entry.completedTotals()
                .map(totals -> String.format("%,d", totals.itemCount())).orElse(UNKNOWN));
        showAs(sizeColumn, entry -> entry.completedTotals()
                .map(totals -> DisplayFormat.bytes(totals.processedBytes())).orElse(UNKNOWN));
        showAs(durationColumn, entry -> entry.status().isTerminal()
                ? DisplayFormat.duration(entry.duration()) : UNKNOWN);
        showAs(statusColumn, ActivityRecord::status);
        statusColumn.setCellFactory(_ -> new StatusCell());

        prepareFilter(typeFilter, OperationType.values(), "All operations", OperationType::displayName);
        prepareFilter(statusFilter, OperationStatus.values(), "All statuses", OperationStatus::displayName);
        table.getSelectionModel().selectedItemProperty().subscribe(this::showDetails);
        history.addListener(this::refresh);
        refresh();
    }

    @FXML
    private void clearHistory() {
        boolean mustConfirm = context.settings().current().confirmations().clearActivity();
        if (!mustConfirm || context.dialogs().confirm(
                "Clear the activity history?",
                "All finished operations are removed from this list.",
                "Clear history")) {
            history.clearFinished();
        }
    }

    private void refresh() {
        Optional<Long> selectedId =
                Optional.ofNullable(table.getSelectionModel().getSelectedItem()).map(ActivityRecord::id);
        List<ActivityRecord> visible = history.records().stream().filter(this::matchesFilters).toList();
        table.getItems().setAll(visible);
        visible.stream()
                .filter(entry -> selectedId.filter(id -> id == entry.id()).isPresent())
                .findFirst()
                .ifPresent(table.getSelectionModel()::select);
        clearButton.setDisable(history.records().stream().noneMatch(entry -> entry.status().isTerminal()));
    }

    private boolean matchesFilters(ActivityRecord entry) {
        OperationType type = typeFilter.getValue();
        OperationStatus status = statusFilter.getValue();
        return (type == null || type == entry.type()) && (status == null || status == entry.status());
    }

    private void showDetails(ActivityRecord entry) {
        if (entry == null) {
            details.setText("Select an operation to see its details.");
            return;
        }

        String outcome = switch (entry.status()) {
            case PENDING -> "The operation is waiting to start.";
            case IN_PROGRESS -> "The operation is running.";
            case COMPLETED -> "The operation completed successfully.";
            case FAILED -> entry.failure().orElseThrow();
            case CANCELLED -> "The operation was cancelled. No output was created.";
        };
        details.setText(entry.type().displayName() + " #" + entry.id() + "   " + outcome);
    }

    private <T> void prepareFilter(ComboBox<T> filter, T[] values, String allLabel, Function<T, String> label) {
        filter.getItems().add(null);
        filter.getItems().addAll(values);
        filter.setConverter(new StringConverter<>() {
            @Override
            public String toString(T value) {
                return value == null ? allLabel : label.apply(value);
            }

            @Override
            public T fromString(String text) {
                throw new UnsupportedOperationException("The filter is not editable");
            }
        });
        filter.setButtonCell(new FilterCell<>(filter));
        filter.setCellFactory(_ -> new FilterCell<>(filter));
        filter.valueProperty().subscribe(() -> refresh());
    }

    private static <T> void showAs(TableColumn<ActivityRecord, T> column, Function<ActivityRecord, T> value) {
        column.setCellValueFactory(features -> new ReadOnlyObjectWrapper<>(value.apply(features.getValue())));
    }

    /**
     * Shows the label for {@code null}, which JavaFX would otherwise render as an empty cell.
     */
    private static final class FilterCell<T> extends ListCell<T> {

        private final ComboBox<T> filter;

        private FilterCell(ComboBox<T> filter) {
            this.filter = filter;
        }

        @Override
        protected void updateItem(T item, boolean empty) {
            super.updateItem(item, empty);
            setText(empty && getIndex() > 0 ? "" : filter.getConverter().toString(item));
        }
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
