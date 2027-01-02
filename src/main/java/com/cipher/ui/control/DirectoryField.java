package com.cipher.ui.control;

import com.cipher.service.PathText;
import java.nio.file.Path;
import java.util.Optional;
import java.util.function.Function;
import javafx.beans.property.StringProperty;
import javafx.scene.control.Button;
import javafx.scene.control.TextField;

/**
 * An input for a directory that can be typed or selected in a dialog. It does not check whether the directory exists.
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
     * @param selector the dialog, which receives the entered path, if there is one, and returns the selected one
     */
    public void setFolderSelector(Function<Optional<Path>, Optional<Path>> selector) {
        folderSelector = selector;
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
        folderSelector.apply(PathText.fullPath(input.getText())).map(Path::toString).ifPresent(input::setText);
    }
}
