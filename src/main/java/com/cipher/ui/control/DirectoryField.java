package com.cipher.ui.control;

import javafx.beans.property.StringProperty;
import javafx.scene.control.Button;
import javafx.scene.control.TextField;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;

import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.Optional;
import java.util.function.Function;

/**
 * An input for an existing directory that can be typed or selected in a dialog.
 */
public final class DirectoryField extends HBox {

    private final TextField input = new TextField();
    private Function<Optional<Path>, Optional<Path>> folderSelector = _ -> Optional.empty();

    /**
     * Creates an empty field.
     */
    public DirectoryField() {
        Region folder = new Region();
        folder.getStyleClass().addAll("icon", "icon-folder");
        Button browse = new Button();
        browse.setGraphic(folder);
        browse.getStyleClass().add("icon-button");
        browse.setTooltip(new Tooltip("Select a folder"));
        browse.setAccessibleText("Select a folder");
        browse.setOnAction(_ -> selectDirectory());

        input.getStyleClass().add("technical");
        HBox.setHgrow(input, Priority.ALWAYS);
        getChildren().addAll(input, browse);
        getStyleClass().add("input-group");
    }

    /**
     * Sets the dialog that the button opens.
     *
     * @param selector the dialog, which receives the entered directory and returns the selected one
     */
    public void setFolderSelector(Function<Optional<Path>, Optional<Path>> selector) {
        folderSelector = selector;
    }

    /**
     * Returns the entered directory.
     *
     * @return the directory, or an empty result unless the text is the absolute path of an existing directory
     */
    public Optional<Path> directory() {
        try {
            return Optional.of(Path.of(input.getText().strip()))
                    .filter(Path::isAbsolute)
                    .filter(Files::isDirectory);
        } catch (InvalidPathException _) {
            return Optional.empty();
        }
    }

    /**
     * Returns the property that holds the entered text.
     *
     * @return the text property
     */
    public StringProperty textProperty() {
        return input.textProperty();
    }

    /**
     * Returns the hint shown while the field is empty.
     *
     * @return the prompt text
     */
    public String getPromptText() {
        return input.getPromptText();
    }

    /**
     * Sets the hint shown while the field is empty, which also serves as the accessible name.
     *
     * @param text the prompt text
     */
    public void setPromptText(String text) {
        input.setPromptText(text);
        input.setAccessibleText(text);
    }

    private void selectDirectory() {
        folderSelector.apply(directory()).map(Path::toString).ifPresent(input::setText);
    }
}
