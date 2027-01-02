package com.cipher.ui;

import com.cipher.FxToolkit;
import com.cipher.FxToolkitExtension;
import java.nio.file.Path;
import java.util.List;
import javafx.scene.Scene;
import javafx.scene.text.Text;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;


import static org.junit.jupiter.api.Assertions.assertEquals;

@ExtendWith(FxToolkitExtension.class)
class LocationListTest {

    @Test
    void underscoresInDriveLabelsAreShown() throws Exception {
        FxToolkit.run(() -> {
            var list = new LocationList();
            list.show(List.of(new BrowserLocation("USB_STICK (E:)", Path.of("drive"))), _ -> {
            });
            new Scene(list, 300, 100);

            FxToolkit.layOut(list);

            assertEquals("USB_STICK (E:)", ((Text) list.lookup(".text")).getText());
        });
    }
}
