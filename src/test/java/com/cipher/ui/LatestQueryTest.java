package com.cipher.ui;

import com.cipher.FxToolkit;
import com.cipher.FxToolkitExtension;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import javafx.beans.property.SimpleBooleanProperty;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;


import static org.junit.jupiter.api.Assertions.assertEquals;

@ExtendWith(FxToolkitExtension.class)
class LatestQueryTest {

    private final LatestQuery queries = new LatestQuery();
    private final List<String> results = new ArrayList<>();
    private final CompletableFuture<Thread> slowThread = new CompletableFuture<>();
    private final CountDownLatch release = new CountDownLatch(1);

    @Test
    void slowerEarlierResultIsIgnored() throws Exception {
        var reported = new SimpleBooleanProperty();
        FxToolkit.run(() -> {
            runSlowQuery();
            queries.run(() -> "second", result -> {
                results.add(result);
                reported.set(true);
            }, _ -> results.add("failure"));
        });

        finishSlowQuery();
        FxToolkit.await(() -> reported);

        assertEquals(List.of("second"), results);
    }

    @Test
    void discardedResultIsIgnored() throws Exception {
        FxToolkit.run(() -> {
            runSlowQuery();
            queries.discard();
        });

        finishSlowQuery();

        assertEquals(List.of(), FxToolkit.call(() -> results));
    }

    private void runSlowQuery() {
        queries.run(() -> {
            slowThread.complete(Thread.currentThread());
            release.await();
            return "first";
        }, results::add, _ -> results.add("failure"));
    }

    private void finishSlowQuery() throws Exception {
        release.countDown();
        slowThread.get().join();
    }
}
