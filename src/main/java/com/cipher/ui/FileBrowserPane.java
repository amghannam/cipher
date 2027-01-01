package com.cipher.ui;

import com.cipher.container.EntryPath;
import com.cipher.exception.FileProcessingException;
import com.cipher.operation.FailureDescription;
import com.cipher.ui.control.StatusLabel;
import com.cipher.ui.control.Tone;
import javafx.beans.binding.Bindings;
import javafx.beans.property.ReadOnlyBooleanProperty;
import javafx.beans.property.ReadOnlyBooleanWrapper;
import javafx.css.PseudoClass;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.SelectionMode;
import javafx.scene.control.TextField;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.VBox;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * Browses folders to select files, a container, or a folder in the style of the application.
 */
final class FileBrowserPane extends VBox {

    private static final PseudoClass CURRENT = PseudoClass.getPseudoClass("current");

    private final BrowserMode mode;
    private final ReadOnlyBooleanWrapper ready = new ReadOnlyBooleanWrapper();
    private Runnable confirmationHandler = () -> {
    };
    private Path requested;
    private Path folder;

    @FXML
    private Button upButton;
    @FXML
    private TextField pathField;
    @FXML
    private TextField filterField;
    @FXML
    private VBox locations;
    @FXML
    private FolderTable table;
    @FXML
    private Label placeholder;
    @FXML
    private CheckBox showHidden;
    @FXML
    private CheckBox showAllTypes;
    @FXML
    private Button newFolderButton;
    @FXML
    private Node newFolderRow;
    @FXML
    private TextField newFolderName;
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
        List.of(newFolderRow, newFolderButton, showAllTypes)
                .forEach(node -> node.managedProperty().bind(node.visibleProperty()));
        newFolderRow.setVisible(false);
        newFolderButton.setVisible(mode == BrowserMode.FOLDER);
        showAllTypes.setVisible(mode == BrowserMode.CONTAINER);
        upButton.setDisable(true);
        observeInput();
        BackgroundTasks.run(BrowserLocation::findAll, this::showLocations, this::showFailure);
    }

    /**
     * Returns whether the current selection can be confirmed.
     *
     * @return the property
     */
    ReadOnlyBooleanProperty readyProperty() {
        return ready.getReadOnlyProperty();
    }

    /**
     * Sets the action for a double-click on a selectable file.
     *
     * @param handler the action
     */
    void setOnConfirmed(Runnable handler) {
        confirmationHandler = handler;
    }

    /**
     * Returns the selected paths. Without a selected entry, a browser for folders selects the folder it shows.
     *
     * @return the paths, or an empty list if the selection cannot be confirmed
     */
    List<Path> selection() {
        List<FolderEntry> selected = table.selectedEntries();
        if (mode == BrowserMode.FOLDER && selected.isEmpty()) {
            return Optional.ofNullable(folder).stream().toList();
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

    /**
     * Moves the keyboard focus to the contents of the folder.
     */
    void focusContents() {
        table.requestFocus();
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
        Bindings.size(table.getSelectionModel().getSelectedItems()).subscribe(() -> describeSelection());
        table.getSelectionModel().selectedItemProperty().subscribe(() -> describeSelection());
        filterField.textProperty().subscribe(() -> applyFilter());
        showHidden.selectedProperty().subscribe(() -> applyFilter());
        showAllTypes.selectedProperty().subscribe(() -> applyFilter());
    }

    private void open(Path path, Path highlighted) {
        Path target = path.toAbsolutePath().normalize();
        requested = target;
        ready.set(false);
        status.show(Tone.ACTIVE, "Opening folder");
        BackgroundTasks.run(
                () -> {
                    Path opened = Files.isRegularFile(target) ? target.getParent() : target;
                    return new Listing(opened, FolderEntry.list(opened));
                },
                listing -> {
                    if (target.equals(requested)) {
                        show(listing, highlighted);
                    }
                },
                failure -> {
                    if (target.equals(requested)) {
                        showFailure(failure);
                    }
                });
    }

    private void show(Listing listing, Path highlighted) {
        folder = listing.folder();
        pathField.setText(folder.toString());
        upButton.setDisable(folder.getParent() == null);
        newFolderRow.setVisible(false);
        filterField.clear();
        table.show(listing.entries());
        table.getItems().stream().filter(entry -> entry.path().equals(highlighted)).findFirst().ifPresent(entry -> {
            table.getSelectionModel().select(entry);
            table.scrollTo(entry);
        });
        markCurrentLocation();
        describeSelection();
        Motion.fadeIn(table);
    }

    private void showFailure(FailureDescription failure) {
        ready.set(!selection().isEmpty());
        status.show(Tone.ERROR, failure.summary());
    }

    private void showLocations(List<BrowserLocation> found) {
        for (BrowserLocation location : found) {
            Button button = new Button(location.name());
            button.getStyleClass().addAll("quiet-button", "location");
            button.setMaxWidth(Double.MAX_VALUE);
            button.setUserData(location.path());
            button.setOnAction(_ -> open(location.path()));
            locations.getChildren().add(button);
        }

        markCurrentLocation();
    }

    private void markCurrentLocation() {
        locations.getChildren()
                .forEach(node -> node.pseudoClassStateChanged(CURRENT, node.getUserData().equals(folder)));
    }

    private void describeSelection() {
        List<FolderEntry> selected = table.selectedEntries();
        List<Path> selection = selection();
        ready.set(!selection.isEmpty());

        if (mode == BrowserMode.FOLDER && !selection.isEmpty()) {
            status.show(Tone.NEUTRAL, "Folder: " + selection.getFirst());
        } else if (!selection.isEmpty()) {
            long bytes = selected.stream().mapToLong(FolderEntry::size).sum();
            status.show(Tone.NEUTRAL, DisplayFormat.count(selection.size(), "file") + " selected, "
                    + DisplayFormat.bytes(bytes));
        } else {
            status.show(Tone.NEUTRAL, selected.isEmpty()
                    ? "Nothing selected"
                    : "Double-click a folder to open it");
        }
    }

    private void applyFilter() {
        String text = filterField.getText().strip().toLowerCase(Locale.ROOT);
        table.filter(entry -> mode.lists(entry, showAllTypes.isSelected())
                && (showHidden.isSelected() || !entry.hidden())
                && entry.name().toLowerCase(Locale.ROOT).contains(text));
        placeholder.setText(text.isEmpty() ? mode.emptyText() : "No name matches the filter.");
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
        String text = pathField.getText().strip().replace("\"", ""); // Windows copies paths with quotation marks.
        try {
            Path path = Path.of(text);
            if (path.isAbsolute()) {
                open(path);
                return;
            }
        } catch (InvalidPathException _) {
            // The message below applies to unusable and relative paths alike.
        }

        status.show(Tone.WARNING, "Enter the full path of a folder");
    }

    @FXML
    private void leaveFilter(ActionEvent event) {
        event.consume();
        table.requestFocus();
        table.getSelectionModel().selectFirst();
    }

    @FXML
    private void startNewFolder() {
        newFolderRow.setVisible(true);
        newFolderName.clear();
        newFolderName.requestFocus();
    }

    @FXML
    private void createFolder(ActionEvent event) {
        event.consume();
        String name = newFolderName.getText().strip();
        if (folder == null || !EntryPath.isSafeName(name)) {
            status.show(Tone.WARNING, "Enter a valid folder name");
            return;
        }

        Path created = folder.resolve(name);
        if (Files.exists(created)) {
            status.show(Tone.WARNING, "This name is already in use");
            return;
        }

        BackgroundTasks.run(() -> createFolder(created), this::open, this::showFailure);
    }

    private static Path createFolder(Path path) {
        try {
            return Files.createDirectory(path);
        } catch (IOException e) {
            throw new FileProcessingException(e, path);
        }
    }

    /**
     * The contents of a folder at the time it was opened.
     */
    private record Listing(Path folder, List<FolderEntry> entries) {
    }
}
