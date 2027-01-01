package com.cipher.ui.control;

import javafx.css.PseudoClass;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ContentDisplay;
import javafx.scene.control.Label;
import javafx.scene.input.DragEvent;
import javafx.scene.input.TransferMode;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.io.File;
import java.nio.file.Path;
import java.util.List;
import java.util.function.Consumer;

/**
 * An area that accepts files and directories by drag and drop, and that acts as a button for everyone who prefers the
 * keyboard or a file dialog.
 */
public final class DropZone extends Button {

    private static final PseudoClass DRAG_OVER = PseudoClass.getPseudoClass("drag-over");
    private static final double CONTENT_SPACING = 6;

    private final Label title = new Label();
    private final Label description = new Label();
    private Consumer<List<Path>> dropHandler = _ -> {
    };

    /**
     * Creates a drop zone.
     */
    public DropZone() {
        Region symbol = new Region();
        symbol.getStyleClass().addAll("icon", "icon-drop");
        title.getStyleClass().add("drop-zone-title");
        description.getStyleClass().add("drop-zone-description");
        VBox content = new VBox(CONTENT_SPACING, symbol, title, description);
        content.setAlignment(Pos.CENTER);

        setGraphic(content);
        setContentDisplay(ContentDisplay.GRAPHIC_ONLY);
        setMaxSize(Double.MAX_VALUE, Double.MAX_VALUE);
        getStyleClass().setAll("drop-zone");
        accessibleTextProperty().bind(title.textProperty().concat(". ").concat(description.textProperty()));
        setOnDragOver(this::acceptFiles);
        setOnDragExited(_ -> pseudoClassStateChanged(DRAG_OVER, false));
        setOnDragDropped(this::receiveFiles);
    }

    /**
     * Sets the receiver of dropped items.
     *
     * @param handler the handler, which receives at least one path per call
     */
    public void setOnPathsDropped(Consumer<List<Path>> handler) {
        dropHandler = handler;
    }

    /**
     * Returns the title.
     *
     * @return the title
     */
    public String getTitle() {
        return title.getText();
    }

    /**
     * Sets the title.
     *
     * @param text the title
     */
    public void setTitle(String text) {
        title.setText(text);
    }

    /**
     * Returns the description.
     *
     * @return the description
     */
    public String getDescription() {
        return description.getText();
    }

    /**
     * Sets the description.
     *
     * @param text the description
     */
    public void setDescription(String text) {
        description.setText(text);
    }

    private void acceptFiles(DragEvent event) {
        if (event.getDragboard().hasFiles()) {
            event.acceptTransferModes(TransferMode.COPY);
            pseudoClassStateChanged(DRAG_OVER, true);
        }

        event.consume();
    }

    private void receiveFiles(DragEvent event) {
        List<Path> paths = event.getDragboard().getFiles().stream().map(File::toPath).toList();
        event.setDropCompleted(!paths.isEmpty());
        event.consume();

        if (!paths.isEmpty()) {
            dropHandler.accept(paths);
        }
    }
}
