package com.cipher.ui;

import com.cipher.container.EntryPath;
import com.cipher.container.Manifest;
import com.cipher.ui.control.StatusLabel;
import com.cipher.ui.control.Tone;
import java.util.List;
import javafx.beans.InvalidationListener;
import javafx.beans.property.ReadOnlyBooleanProperty;
import javafx.beans.property.ReadOnlyBooleanWrapper;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.scene.control.SelectionMode;
import javafx.scene.control.TextField;
import javafx.scene.layout.VBox;

/**
 * Lists the contents of a container, in which the user can select files and folders.
 */
final class ContentsPane extends VBox implements SelectionPane<EntryPath> {

    private final ReadOnlyBooleanWrapper ready = new ReadOnlyBooleanWrapper();
    private final String totals;

    @FXML
    private TextField filterField;
    @FXML
    private EntryTable<ContentEntry> table;
    @FXML
    private StatusLabel status;

    /**
     * Creates a list.
     *
     * @param contents the contents of a container
     */
    ContentsPane(Manifest contents) {
        ViewLoader.loadInto(this, "/fxml/contents.fxml");
        totals = DisplayFormat.count(contents.entries().size(), "item") + ", "
                + DisplayFormat.bytes(contents.totalSize());
        table.getSelectionModel().setSelectionMode(SelectionMode.MULTIPLE);
        table.show(contents.entries().stream().map(ContentEntry::new).toList());
        table.getSelectionModel().getSelectedItems().addListener((InvalidationListener) _ -> followSelection());
        filterField.textProperty().subscribe(text -> table.filterByName(text, _ -> true));
        followSelection();
    }

    @Override
    public ReadOnlyBooleanProperty readyProperty() {
        return ready.getReadOnlyProperty();
    }

    @Override
    public List<EntryPath> selection() {
        return table.selectedEntries().stream().map(ContentEntry::path).toList();
    }

    @Override
    public void setOnConfirmed(Runnable handler) {
        table.setOnActivated(_ -> handler.run());
    }

    @Override
    public void focusContents() {
        table.requestFocus();
    }

    private void followSelection() {
        int count = selection().size();
        ready.set(count > 0);
        status.show(Tone.NEUTRAL, count == 0 ? totals : DisplayFormat.count(count, "item") + " selected");
    }

    @FXML
    private void leaveFilter(ActionEvent event) {
        event.consume();
        table.focusFirst();
    }
}
