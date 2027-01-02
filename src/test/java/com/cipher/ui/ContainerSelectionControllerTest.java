package com.cipher.ui;

import com.cipher.FxToolkit;
import com.cipher.FxToolkitExtension;
import com.cipher.container.ContainerEngine;
import com.cipher.crypto.KeyDerivationPolicy;
import com.cipher.operation.ActivityHistory;
import com.cipher.operation.OperationRunner;
import com.cipher.service.InspectionService;
import com.cipher.ui.control.DropZone;
import java.nio.file.Path;
import java.time.Clock;
import java.util.List;
import javafx.application.Platform;
import javafx.fxml.FXMLLoader;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;


import static org.junit.jupiter.api.Assertions.assertEquals;

@ExtendWith(FxToolkitExtension.class)
class ContainerSelectionControllerTest {

    private static final Path SAMPLE = Path.of("src/test/resources/containers/sample-v1.cph");

    @Test
    void userLearnsThatOnlyFirstOfSeveralContainersIsSelected() throws Exception {
        try (var runner = new OperationRunner(Platform::runLater, new ActivityHistory(), Clock.systemUTC())) {
            FXMLLoader view = FxToolkit.call(() -> load(runner));
            ContainerSelectionController controller = view.getController();

            FxToolkit.run(() -> controller.selectFirst(List.of(SAMPLE, Path.of("other.cph"))));
            FxToolkit.await(() -> controller.inspectionProperty().isNotNull());

            var dropZone = (DropZone) view.getNamespace().get("dropZone");
            assertEquals("sample-v1.cph", FxToolkit.call(dropZone::getTitle));
            assertEquals("Only the first of 2 items was selected. Drop another container here, or click to select one.",
                    FxToolkit.call(dropZone::getDescription));
        }
    }

    private static FXMLLoader load(OperationRunner runner) {
        var context = new InterfaceContext(new OperationCenter(runner, _ -> {
        }), null, null);
        var service = new InspectionService(new ContainerEngine(KeyDerivationPolicy.standard()));
        return new ViewLoader(_ -> new ContainerSelectionController(context, service))
                .load("/fxml/container-selection.fxml");
    }
}
