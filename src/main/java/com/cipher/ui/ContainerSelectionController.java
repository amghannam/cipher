package com.cipher.ui;

import com.cipher.container.ContainerHeader;
import com.cipher.exception.ContainerProblem;
import com.cipher.operation.FailureDescription;
import com.cipher.service.ContainerInspection;
import com.cipher.service.InspectionService;
import com.cipher.ui.control.DropZone;
import com.cipher.ui.control.StatusLabel;
import com.cipher.ui.control.Tone;
import javafx.beans.property.ReadOnlyObjectProperty;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.fxml.FXML;
import javafx.scene.Node;
import javafx.scene.control.Label;

import java.nio.file.Path;
import java.util.Optional;

/**
 * Controls the selection of a container and shows its public information. The Decrypt and Inspect screens share it.
 */
public final class ContainerSelectionController {

    private static final String UNKNOWN = "\u2014";

    private final InterfaceContext context;
    private final InspectionService service;
    private final ReadOnlyObjectWrapper<ContainerInspection> inspection = new ReadOnlyObjectWrapper<>();
    private Path selected;

    @FXML
    private Node root;
    @FXML
    private DropZone dropZone;
    @FXML
    private StatusLabel structure;
    @FXML
    private Label structureExplanation;
    @FXML
    private Label filename;
    @FXML
    private Label size;
    @FXML
    private Label version;
    @FXML
    private Label encryption;
    @FXML
    private Label keyDerivation;
    @FXML
    private Label parameters;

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
        selected = container;
        BackgroundTasks.run(
                () -> service.inspect(container),
                result -> show(container, result),
                failure -> showFailure(container, failure));
    }

    /**
     * Returns to the state without a selected container.
     */
    public void clear() {
        selected = null;
        inspection.set(null);
        dropZone.setTitle("DROP A CONTAINER HERE");
        dropZone.setDescription("Select an encrypted .cph file.");
        filename.setText(UNKNOWN);
        size.setText(UNKNOWN);
        showHeader(Optional.empty());
        structure.show(Tone.NEUTRAL, "No container selected");
        structureExplanation.setText("File and folder names stay hidden until the passphrase is entered.");
    }

    @FXML
    private void initialize() {
        dropZone.setOnPathsDropped(paths -> select(paths.getFirst()));
        context.operations().activeProperty().subscribe(active -> root.setDisable(active != null));
        clear();
    }

    @FXML
    private void chooseContainer() {
        context.dialogs().selectContainer().ifPresent(this::select);
    }

    private void show(Path container, ContainerInspection result) {
        if (!container.equals(selected)) {
            return; // A newer selection replaced this one while it was being examined.
        }

        inspection.set(result);
        showFile(container, DisplayFormat.bytes(result.size()));
        showHeader(result.header());
        result.problem().ifPresentOrElse(this::showProblem, this::showValidStructure);
    }

    private void showFailure(Path container, FailureDescription failure) {
        if (!container.equals(selected)) {
            return;
        }

        inspection.set(null);
        showFile(container, UNKNOWN);
        showHeader(Optional.empty());
        structure.show(Tone.ERROR, "File not readable");
        structureExplanation.setText(failure.summary() + " " + failure.advice());
    }

    private void showFile(Path container, String formattedSize) {
        dropZone.setTitle(container.getFileName().toString());
        dropZone.setDescription("Drop another container here, or click to select one.");
        filename.setText(container.getFileName().toString());
        size.setText(formattedSize);
    }

    private void showHeader(Optional<ContainerHeader> header) {
        version.setText(header.map(value -> "CPH " + value.version()).orElse(UNKNOWN));
        encryption.setText(header.map(value -> value.encryptionSuite().displayName()).orElse(UNKNOWN));
        keyDerivation.setText(header.map(value -> value.keyDerivationAlgorithm().displayName()).orElse(UNKNOWN));
        parameters.setText(header
                .map(value -> DisplayFormat.count(value.iterations(), "iteration") + ", "
                        + value.salt().length * Byte.SIZE + "-bit salt")
                .orElse(UNKNOWN));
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
