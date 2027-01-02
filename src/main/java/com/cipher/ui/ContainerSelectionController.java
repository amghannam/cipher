package com.cipher.ui;

import com.cipher.container.ContainerEngine;
import com.cipher.container.ContainerHeader;
import com.cipher.exception.ContainerProblem;
import com.cipher.operation.FailureDescription;
import com.cipher.service.ContainerInspection;
import com.cipher.service.InspectionService;
import com.cipher.service.PathText;
import com.cipher.ui.control.DropZone;
import com.cipher.ui.control.Fact;
import com.cipher.ui.control.StatusLabel;
import com.cipher.ui.control.Tone;
import java.nio.file.Path;
import java.util.Optional;
import javafx.beans.property.ReadOnlyObjectProperty;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.fxml.FXML;
import javafx.scene.Node;
import javafx.scene.control.Label;

/**
 * Controls the selection of a container and shows its public information. The Decrypt and Inspect screens share it.
 */
public final class ContainerSelectionController {


    private final InterfaceContext context;
    private final InspectionService service;
    private final ReadOnlyObjectWrapper<ContainerInspection> inspection = new ReadOnlyObjectWrapper<>();
    private final LatestQuery inspections = new LatestQuery();

    @FXML
    private Node root;
    @FXML
    private DropZone dropZone;
    @FXML
    private StatusLabel structure;
    @FXML
    private Label structureExplanation;
    @FXML
    private Fact filename;
    @FXML
    private Fact size;
    @FXML
    private Fact version;
    @FXML
    private Fact encryption;
    @FXML
    private Fact keyDerivation;
    @FXML
    private Fact parameters;

    /**
     * Creates the controller.
     *
     * @param context the shared collaborators
     * @param service the inspection service
     */
    public ContainerSelectionController(InterfaceContext context, InspectionService service) {
        this.context = context;
        this.service = service;
    }

    /**
     * Returns the property that holds the public information of the selected container.
     *
     * @return the property, whose value is {@code null} until a readable file is selected
     */
    public ReadOnlyObjectProperty<ContainerInspection> inspectionProperty() {
        return inspection.getReadOnlyProperty();
    }

    /**
     * Returns the selected container if its structure is valid.
     *
     * @return the container, or an empty result
     */
    public Optional<Path> validContainer() {
        return Optional.ofNullable(inspection.get())
                .filter(result -> result.problem().isEmpty())
                .map(ContainerInspection::file);
    }

    /**
     * Selects a file and examines it in the background.
     *
     * @param container the file
     */
    public void select(Path container) {
        inspections.run(
                () -> service.inspect(container),
                result -> show(container, result),
                failure -> showFailure(container, failure));
    }

    /**
     * Returns to the state without a selected container.
     */
    public void clear() {
        inspections.discard();
        inspection.set(null);
        dropZone.setTitle("DROP A CONTAINER HERE");
        dropZone.setDescription("Select an encrypted " + ContainerEngine.FILE_EXTENSION + " file.");
        filename.setValue(DisplayFormat.UNKNOWN);
        size.setValue(DisplayFormat.UNKNOWN);
        showHeader(Optional.empty());
        structure.show(Tone.NEUTRAL, "No container selected");
        structureExplanation.setText("File and folder names stay hidden until the passphrase is entered.");
    }

    @FXML
    private void initialize() {
        dropZone.setOnPathsDropped(paths -> select(paths.getFirst()));
        root.disableProperty().bind(context.operations().busyProperty());
        clear();
    }

    @FXML
    private void chooseContainer() {
        context.dialogs().selectContainer().ifPresent(this::select);
    }

    private void show(Path container, ContainerInspection result) {
        inspection.set(result);
        showFile(container, DisplayFormat.bytes(result.size()));
        showHeader(result.header());
        result.problem().ifPresentOrElse(this::showProblem, this::showValidStructure);
    }

    private void showFailure(Path container, FailureDescription failure) {
        inspection.set(null);
        showFile(container, DisplayFormat.UNKNOWN);
        showHeader(Optional.empty());
        structure.show(Tone.ERROR, "File not readable");
        structureExplanation.setText(failure.summary() + " " + failure.advice());
    }

    private void showFile(Path container, String formattedSize) {
        var name = PathText.nameOf(container);
        dropZone.setTitle(name);
        dropZone.setDescription("Drop another container here, or click to select one.");
        filename.setValue(name);
        size.setValue(formattedSize);
    }

    private void showHeader(Optional<ContainerHeader> header) {
        version.setValue(DisplayFormat.orUnknown(header, value -> "CPH " + value.version()));
        encryption.setValue(DisplayFormat.orUnknown(header, value -> value.encryptionSuite().displayName()));
        keyDerivation.setValue(DisplayFormat.orUnknown(header, value -> value.keyDerivationAlgorithm().displayName()));
        parameters.setValue(DisplayFormat.orUnknown(header, value ->
                DisplayFormat.count(value.iterations(), "iteration") + ", "
                        + value.salt().length * Byte.SIZE + "-bit salt"));
    }

    private void showValidStructure() {
        structure.show(Tone.SUCCESS, "Structure valid");
        structureExplanation.setText(
                "The file is well formed. Only the passphrase can show whether its contents are authentic.");
    }

    private void showProblem(ContainerProblem problem) {
        boolean unsupported = problem == ContainerProblem.UNSUPPORTED_VERSION
                || problem == ContainerProblem.UNSUPPORTED_ALGORITHM;
        structure.show(unsupported ? Tone.WARNING : Tone.ERROR, switch (problem) {
            case NOT_A_CONTAINER -> "Not a container";
            case UNSUPPORTED_VERSION, UNSUPPORTED_ALGORITHM -> "Unsupported format";
            case TRUNCATED, MALFORMED -> "Container damaged";
        });
        structureExplanation.setText(problem.description());
    }
}
