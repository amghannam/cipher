package com.cipher.ui;

import com.cipher.FxToolkit;
import com.cipher.FxToolkitExtension;
import javafx.beans.property.SimpleBooleanProperty;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

@ExtendWith(FxToolkitExtension.class)
class BackgroundTasksTest {

    @Test
    void errorIsReportedLikeAnyFailure() throws Exception {
        var failed = new SimpleBooleanProperty();

        BackgroundTasks.run(() -> {
            throw new StackOverflowError();
        }, _ -> {
        }, _ -> failed.set(true));

        FxToolkit.await(() -> failed);
    }
}
