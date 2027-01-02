package com.cipher.ui;

import com.cipher.operation.FailureDescription;
import java.nio.file.Path;
import java.util.List;
import java.util.function.Consumer;
import javafx.css.PseudoClass;
import javafx.scene.control.Button;
import javafx.scene.layout.VBox;

/**
 * Lists the starting points of the file browser and highlights the one that the browser shows.
 */
public final class LocationList extends VBox {

    private static final PseudoClass CURRENT = PseudoClass.getPseudoClass("current");

    private Path current;

    /**
     * Creates an empty list. The FXML loader calls this constructor.
     */
    public LocationList() {
        // The locations arrive later because finding them may take a moment.
    }

    /**
     * Finds the locations in the background and adds them to the list.
     *
     * @param onSelected the receiver of a location that the user selects
     * @param onFailure  the receiver of a failure to find the locations
     */
    void load(Consumer<Path> onSelected, Consumer<FailureDescription> onFailure) {
        BackgroundTasks.run(BrowserLocation::findAll, found -> show(found, onSelected), onFailure);
    }

    /**
     * Highlights a location.
     *
     * @param folder the folder that the browser shows, which need not be one of the locations
     */
    void markCurrent(Path folder) {
        current = folder;
        getChildren().forEach(node -> node.pseudoClassStateChanged(CURRENT, node.getUserData().equals(current)));
    }

    /**
     * Adds a button for each location.
     *
     * @param found      the locations
     * @param onSelected the receiver of a location that the user selects
     */
    void show(List<BrowserLocation> found, Consumer<Path> onSelected) {
        found.forEach(location -> getChildren().add(createButton(location, onSelected)));
        markCurrent(current);
    }

    private static Button createButton(BrowserLocation location, Consumer<Path> onSelected) {
        var button = new Button(location.name());
        button.getStyleClass().addAll("quiet-button", "location");
        button.setMnemonicParsing(false); // Drive labels can contain underscores.
        button.setMaxWidth(Double.MAX_VALUE);
        button.setUserData(location.path());
        button.setOnAction(_ -> onSelected.accept(location.path()));
        return button;
    }
}
