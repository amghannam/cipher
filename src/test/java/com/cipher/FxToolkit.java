package com.cipher;

import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicReference;
import javafx.application.Platform;
import javafx.beans.value.ObservableValue;
import javafx.scene.Parent;
import javafx.scene.Scene;

/**
 * Runs user interface tests on JavaFX's headless platform, which the build selects, so they need no display.
 */
public final class FxToolkit {

    private static final long TIMEOUT_SECONDS = 20;
    private static final AtomicReference<Throwable> UNCAUGHT = new AtomicReference<>();

    private FxToolkit() {
        // Prevents instantiation because the toolkit exists once per process.
    }

    public static synchronized void start() throws InterruptedException {
        var started = new CountDownLatch(1);
        try {
            Platform.startup(started::countDown);
        } catch (IllegalStateException _) {
            Platform.runLater(started::countDown); // An earlier test class already started the toolkit.
        }

        Platform.setImplicitExit(false);
        started.await(TIMEOUT_SECONDS, TimeUnit.SECONDS);
        Platform.runLater(() -> Thread.currentThread().setUncaughtExceptionHandler((_, e) -> UNCAUGHT.set(e)));
    }

    /**
     * Runs an action and also fails if JavaFX swallowed an exception, for example one thrown by a listener.
     */
    public static <T> T call(Callable<T> action) throws InterruptedException, ExecutionException, TimeoutException {
        var task = new FutureTask<T>(action);
        Platform.runLater(task);
        T result = task.get(TIMEOUT_SECONDS, TimeUnit.SECONDS);

        Throwable uncaught = UNCAUGHT.getAndSet(null);
        if (uncaught != null) {
            throw new ExecutionException("An exception escaped on the JavaFX thread", uncaught);
        }

        return result;
    }

    public static void run(Runnable action) throws InterruptedException, ExecutionException, TimeoutException {
        call(() -> {
            action.run();
            return null;
        });
    }

    /**
     * Applies the styles and layout of a view as if a window showed it. Must run on the JavaFX thread.
     */
    public static <T extends Parent> T layOut(T view) {
        if (view.getScene() == null) {
            new Scene(view);
        }

        view.applyCss();
        view.layout();
        return view;
    }

    /**
     * Waits until an observable boolean becomes true.
     */
    public static void await(Callable<ObservableValue<Boolean>> condition)
            throws InterruptedException, ExecutionException, TimeoutException {
        var fulfilled = new CountDownLatch(1);
        ObservableValue<Boolean> value = call(() -> {
            ObservableValue<Boolean> observed = condition.call();
            observed.subscribe(current -> {
                if (current) {
                    fulfilled.countDown();
                }
            });
            return observed;
        });

        if (!fulfilled.await(TIMEOUT_SECONDS, TimeUnit.SECONDS)) {
            throw new TimeoutException("The condition was not fulfilled, last value " + value);
        }
    }
}
