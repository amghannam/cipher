package com.cipher.ui.control;

import com.cipher.FxToolkit;
import com.cipher.FxToolkitExtension;
import com.cipher.operation.OperationType;
import java.util.Arrays;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;


import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@ExtendWith(FxToolkitExtension.class)
class FilterBoxTest {

    private FilterBox<OperationType> filter;

    @BeforeEach
    void createFilter() throws Exception {
        filter = FxToolkit.call(FilterBox::new);
        FxToolkit.run(() -> filter.offer(OperationType.values(), "All operations", OperationType::displayName));
    }

    @Test
    void everythingIsAcceptedAtFirst() {
        assertTrue(Arrays.stream(OperationType.values()).allMatch(filter::accepts));
        assertEquals("All operations", filter.getConverter().toString(filter.getValue()));
    }

    @Test
    void onlyChosenValueIsAccepted() throws Exception {
        FxToolkit.run(() -> filter.setValue(OperationType.DECRYPTION));

        assertTrue(filter.accepts(OperationType.DECRYPTION));
        assertFalse(filter.accepts(OperationType.ENCRYPTION));
    }

    @Test
    void firstChoiceShowsEverythingAgain() throws Exception {
        FxToolkit.run(() -> {
            filter.setValue(OperationType.DECRYPTION);
            filter.getSelectionModel().selectFirst();
        });

        assertTrue(filter.accepts(OperationType.ENCRYPTION));
    }
}
