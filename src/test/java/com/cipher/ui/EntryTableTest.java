package com.cipher.ui;

import com.cipher.FxToolkit;
import com.cipher.FxToolkitExtension;
import javafx.scene.Scene;
import javafx.scene.layout.StackPane;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;


import static org.junit.jupiter.api.Assertions.assertTrue;

@ExtendWith(FxToolkitExtension.class)
class EntryTableTest {

    @Test
    void namesReceiveTheAdditionalWidth() throws Exception {
        FxToolkit.run(() -> {
            var table = new EntryTable<ContentEntry>();
            var window = new StackPane(table);
            new Scene(window);
            window.resize(300, 200);
            FxToolkit.layOut(window);

            window.resize(630, 200);
            FxToolkit.layOut(window);

            double nameWidth = table.getColumns().getFirst().getWidth();
            assertTrue(nameWidth > 350, "The width is " + nameWidth);
        });
    }
}
