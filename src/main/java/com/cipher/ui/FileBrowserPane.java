package com.cipher.ui;

import com.cipher.operation.FailureDescription;
import com.cipher.service.PathText;
import com.cipher.ui.control.StatusLabel;
import com.cipher.ui.control.Tone;
import com.cipher.ui.control.Visibility;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;
import javafx.beans.InvalidationListener;
import javafx.beans.property.ReadOnlyBooleanProperty;
import javafx.beans.property.ReadOnlyBooleanWrapper;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.SelectionMode;
import javafx.scene.control.TextField;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.VBox;

/**
 * Browses folders to select files, a container, or a folder in the style of the application.
 */
final class FileBrowserPane extends VBox implements SelectionPane<Path> {

    private final BrowserMode mode;
    private final ReadOnlyBooleanWrapper ready = new ReadOnlyBooleanWrapper();
    private final LatestQuery listings = new LatestQuery();
    private Runnable confirmationHandler = () -> {
    };
    private Path folder;

    @FXML
    private Button upButton;
    @FXML
    private TextField pathField;
    @FXML
    private TextField filterField;
    @FXML
    private LocationList locations;
    @FXML
    private EntryTable<FolderEntry> table;
    @FXML
    private Label placeholder;
    @FXML
    private CheckBox showHidden;
    @FXML
    private CheckBox showAllTypes;
    @FXML
    private Button newFolderButton;
    @FXML
    private NewFolderForm newFolderForm;
    @FXML
    private StatusLabel status;

    /**
     * Creates a browser that does not show a folder yet.
     *
     * @param mode what the user can select
     */
    FileBrowserPane(BrowserMode mode) {
        this.mode = mode;
        ViewLoader.loadInto(this, "/fxml/file-browser.fxml");
        Visibility.collapseWhenHidden(newFolderButton, showAllTypes);
        newFolderButton.setVisible(mode == BrowserMode.FOLDER);
        showAllTypes.setVisible(mode == BrowserMode.CONTAINER);
        upButton.setDisable(true);
        observeInput();
        newFolderForm.connect(status, this::open);
        locations.load(this::open, this::showFailure);
    }

    @Override
    public ReadOnlyBooleanProperty readyProperty() {
        return ready.getReadOnlyProperty();
    }

    @Override
    public void setOnConfirmed(Runnable handler) {
        confirmationHandler = handler;
    }

    /**
     * Returns the selected paths. Without a selected entry, a browser for folders selects the folder it shows, unless
     * the user is entering another path.
     *
     * @return the paths, or an empty list if the selection cannot be confirmed
     */
    @Override
    public List<Path> selection() {
        List<FolderEntry> selected = table.selectedEntries();
        if (mode == BrowserMode.FOLDER && selected.isEmpty()) {
            return isPathEdited() ? List.of() : folder().stream().toList();
        }

        boolean selectable = selected.stream().allMatch(entry -> entry.folder() == (mode == BrowserMode.FOLDER));
        return selectable ? selected.stream().map(FolderEntry::path).toList() : List.of();
    }

    /**
     * Returns the folder that the browser shows.
     *
     * @return the folder, or an empty result if none could be opened
     */
    Optional<Path> folder() {
        return Optional.ofNullable(folder);
    }

    @Override
    public void focusContents() {
        table.requestFocus();
    }

    /**
     * Shows the first folder. The home folder replaces one that cannot be used, such as on a disconnected drive.
     *
     * @param preferred the folder to start with
     */
    void start(Path preferred) {
        list(() -> Files.isDirectory(preferred) ? preferred : BrowserLocation.home(), Optional.empty());
    }

    /**
     * Shows a folder. If the path denotes a file, its folder is shown and the file is selected.
     *
     * @param path the absolute path of a folder or file
     */
    void open(Path path) {
        open(path, path);
    }

    private void observeInput() {
        table.getSelectionModel()
                .setSelectionMode(mode == BrowserMode.FILES ? SelectionMode.MULTIPLE : SelectionMode.SINGLE);
        table.setOnActivated(this::activate);
        table.addEventFilter(KeyEvent.KEY_PRESSED, this::handleKey);
        table.addEventHandler(KeyEvent.KEY_TYPED, this::startFiltering);
        table.getSelectionModel().getSelectedItems().addListener((InvalidationListener) _ -> followSelection());
        table.getSelectionModel().selectedItemProperty().subscribe(() -> followSelection());
        pathField.textProperty().subscribe(() -> followPath());
        filterField.textProperty().subscribe(() -> applyFilter());
        showHidden.selectedProperty().subscribe(() -> applyFilter());
        showAllTypes.selectedProperty().subscribe(() -> applyFilter());
    }

    private void open(Path path, Path highlighted) {
        var target = path.toAbsolutePath().normalize();
        list(() -> Files.isRegularFile(target) ? target.getParent() : target, Optional.of(highlighted));
    }

    private void list(Supplier<Path> location, Optional<Path> highlighted) {
        ready.set(false);
        status.show(Tone.ACTIVE, "Opening folder");
        listings.run(
                () -> {
                    Path opened = location.get();
                    return new Listing(opened, FolderEntry.list(opened));
                },
                listing -> show(listing, highlighted),
                this::showFailure);
    }

    private void show(Listing listing, Optional<Path> highlighted) {
        folder = listing.folder();
        pathField.setText(folder.toString());
        upButton.setDisable(folder.getParent() == null);
        newFolderForm.closeAndMoveTo(folder);
        filterField.clear();
        table.show(listing.entries());
        highlighted.flatMap(this::entryOf).ifPresent(entry -> {
            table.getSelectionModel().select(entry);
            table.scrollTo(entry);
        });
        locations.markCurrent(folder);
        followSelection();
        Motion.fadeIn(table);
    }

    private Optional<FolderEntry> entryOf(Path path) {
        return table.getItems().stream().filter(entry -> entry.path().equals(path)).findFirst();
    }

    private void showFailure(FailureDescription failure) {
        updateReady();
        status.show(Tone.ERROR, failure.summary());
    }

    private void updateReady() {
        ready.set(!selection().isEmpty());
    }

    private void followPath() {
        if (isPathEdited()) {
            table.getSelectionModel().clearSelection(); // Confirming must not return anything but the entered path.
        }

        followSelection();
    }

    private void followSelection() {
        updateReady();
        describeSelection();
    }

    private void describeSelection() {
        List<FolderEntry> selected = table.selectedEntries();
        List<Path> selection = selection();

        if (mode == BrowserMode.FOLDER && !selection.isEmpty()) {
            status.show(Tone.NEUTRAL, "Folder: " + selection.getFirst());
        } else if (!selection.isEmpty()) {
            long bytes = selected.stream().mapToLong(FolderEntry::size).sum();
            status.show(Tone.NEUTRAL, DisplayFormat.count(selection.size(), "file") + " selected, "
                    + DisplayFormat.bytes(bytes));
        } else if (!selected.isEmpty()) {
            status.show(Tone.NEUTRAL, "Double-click a folder to open it");
        } else {
            status.show(Tone.NEUTRAL, isPathEdited() ? "Press Enter to open the entered path" : "Nothing selected");
        }
    }

    private boolean isPathEdited() {
        return folder != null && !pathField.getText().equals(folder.toString());
    }

    private void applyFilter() {
        var text = filterField.getText();
        table.filterByName(text, entry -> mode.lists(entry, showAllTypes.isSelected())
                && (showHidden.isSelected() || !entry.hidden()));
        placeholder.setText(text.isBlank() ? mode.emptyText() : "No name matches the filter.");
    }

    private void activate(FolderEntry entry) {
        if (entry.folder()) {
            open(entry.path());
        } else if (ready.get()) {
            confirmationHandler.run();
        }
    }

    private void handleKey(KeyEvent event) {
        if (event.getCode() == KeyCode.ENTER) {
            Optional.ofNullable(table.getSelectionModel().getSelectedItem()).ifPresent(this::activate);
            event.consume();
        } else if (event.getCode() == KeyCode.BACK_SPACE) {
            openParent();
            event.consume();
        }
    }

    /**
     * Lets the user filter by typing while the table has the focus.
     */
    private void startFiltering(KeyEvent event) {
        String typed = event.getCharacter();
        boolean printable = !typed.isBlank() && !Character.isISOControl(typed.charAt(0));
        if (printable && !event.isShortcutDown() && !event.isAltDown()) {
            filterField.requestFocus();
            filterField.appendText(typed);
            event.consume();
        }
    }

    @FXML
    private void openParent() {
        if (folder != null && folder.getParent() != null) {
            open(folder.getParent(), folder);
        }
    }

    @FXML
    private void openEnteredPath(ActionEvent event) {
        event.consume();
        var text = pathField.getText().strip().replace("\"", ""); // Windows copies paths with quotation marks.
        PathText.parse(text).filter(Path::isAbsolute).ifPresentOrElse(
                this::open, () -> status.show(Tone.WARNING, "Enter the full path of a folder"));
    }

    @FXML
    private void leaveFilter(ActionEvent event) {
        event.consume();
        table.focusFirst();
    }

    @FXML
    private void startNewFolder() {
        newFolderForm.open();
    }

    /**
     * The contents of a folder at the time it was opened.
     */
    private record Listing(Path folder, List<FolderEntry> entries) {
    }
}
