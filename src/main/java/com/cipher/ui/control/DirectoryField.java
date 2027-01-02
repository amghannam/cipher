package com.cipher.ui.control;

import com.cipher.service.PathText;
import java.nio.file.Path;
import java.util.Optional;
import java.util.function.Function;
import javafx.beans.property.StringProperty;
import javafx.scene.control.Button;
import javafx.scene.control.TextField;

/**
 * An input for an existing directory that can be typed or selected in a dialog.
 */
public final class DirectoryField extends InputField {

    private static final String SELECTION = "Select a folder";

    private final TextField input;
    private Function<Optional<Path>, Optional<Path>> folderSelector = _ -> Optional.empty();

    /**
     * Creates an empty field.
     */
    public DirectoryField() {
        this(new TextField(), new Button());
    }

    private DirectoryField(TextField input, Button browse) {
        super(input, browse);
        this.input = input;
        input.getStyleClass().add("technical");
        showIcon(browse, new Icon("folder"), SELECTION);
        browse.setAccessibleText(SELECTION);
        browse.setOnAction(_ -> selectDirectory());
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
        return PathText.existingDirectory(input.getText());
    }

    /**
     * Explains why the field does not contain a destination yet.
     *
     * @return the reason, or an empty result if the directory can be used
     */
    public Optional<String> destinationBlocker() {
        return directory().isPresent()
                ? Optional.empty()
                : Optional.of("Select an existing destination folder.");
    }

    /**
     * Returns the property that holds the entered text.
     *
     * @return the text property
     */
    public StringProperty textProperty() {
        return input.textProperty();
    }

    private void selectDirectory() {
        folderSelector.apply(directory()).map(Path::toString).ifPresent(input::setText);
    }
}
