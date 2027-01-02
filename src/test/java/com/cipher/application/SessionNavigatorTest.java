package com.cipher.application;

import com.cipher.FxToolkit;
import com.cipher.FxToolkitExtension;
import com.cipher.SilentSettings;
import com.cipher.config.LoginAttemptStore;
import com.cipher.config.LoginAttempts;
import com.cipher.operation.OperationOutcome;
import com.cipher.operation.OperationTask;
import com.cipher.operation.OperationType;
import com.cipher.ui.control.Fact;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.function.Consumer;
import java.util.stream.IntStream;
import javafx.beans.binding.Bindings;
import javafx.collections.ObservableSet;
import javafx.css.PseudoClass;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.input.Clipboard;
import javafx.scene.input.KeyCode;
import javafx.scene.input.MouseButton;
import javafx.scene.robot.Robot;
import javafx.stage.Stage;
import javafx.stage.Window;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;


import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Exercises signing in and out with the real views.
 */
@ExtendWith(FxToolkitExtension.class)
class SessionNavigatorTest {

    private static final PseudoClass CURSOR = PseudoClass.getPseudoClass("cursor");
    private static final String SAMPLE_PASSPHRASE = "compatibility sample";
    private static final String SAMPLE = "src/test/resources/containers/sample-v1.cph";

    @TempDir
    private Path directory;
    private Stage stage;
    private SessionNavigator navigator;

    @BeforeEach
    void startApplication() throws Exception {
        SilentSettings.saveTo(directory);
        showLogin();
    }

    private void showLogin() throws Exception {
        show(SessionNavigator::showLogin);
    }

    private void show(Consumer<SessionNavigator> firstScreen) throws Exception {
        FxToolkit.run(() -> {
            stage = new Stage();
            navigator = new SessionNavigator(stage, directory);
            firstScreen.accept(navigator);
            stage.show();
        });
    }

    @AfterEach
    void closeWindow() throws Exception {
        navigator.close();
        FxToolkit.run(stage::close);
    }

    @Test
    void startupAnimationEndsWithLogin() throws Exception {
        restartWithAnimation();
        assertFalse(navigator.context().operations().isBusy()); // Closing the window depends on this state.

        awaitScreen("login");

        signIn();
    }

    @Test
    void startupAnimationCanBeTurnedOff() throws Exception {
        closeWindow();
        SilentSettings.saveTo(directory, false);

        show(SessionNavigator::showStartup);

        assertTrue(isShowing("login"));
        signIn();
    }

    @Test
    void typingCodeSkipsStartupAnimationWithoutLosingDigit() throws Exception {
        restartWithAnimation();

        type(KeyCode.DIGIT0);

        assertEquals(List.of(1), awaitingSlots());
    }

    @Test
    void clickSkipsStartupAnimation() throws Exception {
        restartWithAnimation();

        FxToolkit.run(() -> {
            var robot = new Robot();
            robot.mouseMove(stage.getX() + stage.getWidth() / 2, stage.getY() + stage.getHeight() / 2);
            robot.mouseClick(MouseButton.PRIMARY);
        });

        assertTrue(isShowing("login"));
        assertEquals(List.of(0), awaitingSlots());
    }

    @Test
    void modifierKeyDoesNotSkipStartupAnimation() throws Exception {
        restartWithAnimation();

        type(KeyCode.ALT);

        assertTrue(isShowing("startup"));
    }

    @Test
    void wrongCodeIsDenied() throws Exception {
        type(KeyCode.DIGIT1, KeyCode.DIGIT2, KeyCode.DIGIT3, KeyCode.DIGIT4);

        assertEquals("ACCESS DENIED", accessStatus());
        assertNull(find(".navigation"));
    }

    @Test
    void flashingCursorMarksNextDigit() throws Exception {
        assertEquals(List.of(0), awaitingSlots());
        type(KeyCode.DIGIT0, KeyCode.DIGIT4);
        assertEquals(List.of(2), awaitingSlots());
        type(KeyCode.BACK_SPACE);
        assertEquals(List.of(1), awaitingSlots());

        Node display = find(".code-display");
        ObservableSet<PseudoClass> states = FxToolkit.call(display::getPseudoClassStates);
        FxToolkit.await(() -> Bindings.createBooleanBinding(() -> !states.contains(CURSOR), states));
        FxToolkit.await(() -> Bindings.createBooleanBinding(() -> states.contains(CURSOR), states));
    }

    @Test
    void lockoutRefusesCorrectCodeEvenAfterRestart() throws Exception {
        FxToolkit.run(button(".key")::requestFocus);
        for (int attempt = 0; attempt < 3; attempt++) {
            type(KeyCode.DIGIT1, KeyCode.DIGIT1, KeyCode.DIGIT1, KeyCode.DIGIT1);
        }

        assertLockedOut();
        assertEquals(stage.getScene().getRoot(), FxToolkit.call(() -> stage.getScene().getFocusOwner()));
        closeWindow();
        showLogin();
        type(KeyCode.DIGIT0, KeyCode.DIGIT4, KeyCode.DIGIT5, KeyCode.DIGIT1, KeyCode.ESCAPE, KeyCode.BACK_SPACE);

        assertLockedOut();
        assertTrue(find(".keypad").isDisabled());
        assertEquals(List.of(), awaitingSlots());
    }

    @Test
    void keypadUnlocksWhenLockoutEnds() throws Exception {
        closeWindow();
        long end = System.currentTimeMillis() + 1_500;
        Files.writeString(directory.resolve("login.json"), "{\"failures\": 0, \"lockedUntilMillis\": " + end + "}");
        showLogin();
        Node keypad = find(".keypad");
        assertTrue(keypad.isDisabled());

        FxToolkit.await(() -> keypad.disabledProperty().map(disabled -> !disabled));

        signIn();
    }

    @Test
    void excessiveLockoutIsShortenedOnDisk() throws Exception {
        closeWindow();
        long tomorrow = System.currentTimeMillis() + Duration.ofDays(1).toMillis();
        var store = new LoginAttemptStore(directory);
        store.save(new LoginAttempts(0, tomorrow));

        showLogin();

        long remaining = store.load().lockedUntilMillis() - System.currentTimeMillis();
        assertTrue(remaining > 0 && remaining <= Duration.ofMinutes(30).toMillis(), remaining + " ms");
        assertLockedOut();
    }

    @Test
    void shortcutsDoNotBypassLogin() throws Exception {
        FxToolkit.run(() -> assertTrue(stage.getScene().getAccelerators().isEmpty()));
    }

    @Test
    void containerWaitsForLogin() throws Exception {
        FxToolkit.run(() -> navigator.openAfterLogin(Path.of(SAMPLE).toAbsolutePath()));
        assertNull(find(".navigation"));

        signIn();

        var filename = (Fact) find("#filename");
        FxToolkit.await(() -> filename.valueProperty().map("sample-v1.cph"::equals));
        assertTrue(FxToolkit.call(() -> stage.getScene().getFocusOwner().getStyleClass().contains("password-field")));
    }

    @Test
    void signingOutDiscardsSession() throws Exception {
        signIn();
        TextField passphrase = passphraseField();
        FxToolkit.run(() -> passphrase.setText("secret"));

        FxToolkit.run(() -> signOutButton().fire());
        awaitScreen("login");
        assertEquals("SESSION CLOSED", accessStatus());
        assertTrue(FxToolkit.call(() -> stage.getScene().getAccelerators().isEmpty()));

        signIn();
        assertEquals("", FxToolkit.call(passphraseField()::getText));
    }

    @Test
    void signingOutClearsCopiedPassphrase() throws Exception {
        signIn();
        FxToolkit.run(() -> {
            button("#generateButton").fire();
            button("#copyButton").fire();
            assertTrue(Clipboard.getSystemClipboard().hasString());

            signOutButton().fire();
        });

        awaitScreen("login");

        assertFalse(FxToolkit.call(() -> Clipboard.getSystemClipboard().hasString()));
    }

    @Test
    void applicationIgnoresInputWhileItFadesAway() throws Exception {
        signIn();
        TextField passphrase = passphraseField();
        FxToolkit.run(passphrase::requestFocus);

        FxToolkit.run(() -> {
            signOutButton().fire();
            new Robot().keyType(KeyCode.A);
        });

        assertEquals("", FxToolkit.call(passphrase::getText));
        assertTrue(FxToolkit.call(() -> stage.getScene().getAccelerators().isEmpty()));
    }

    @Test
    void contentsAreNotListedAfterSigningOut() throws Exception {
        FxToolkit.run(() -> navigator.openAfterLogin(Path.of(SAMPLE).toAbsolutePath()));
        signIn();
        var selectButton = (Button) find("#selectButton");
        FxToolkit.run(() -> ((TextField) stage.getScene().getFocusOwner()).setText(SAMPLE_PASSPHRASE));
        FxToolkit.await(() -> selectButton.disabledProperty().map(disabled -> !disabled));

        FxToolkit.run(() -> {
            selectButton.fire();
            signOutButton().fire();
        });
        awaitScreen("login");

        // A dialog would keep the application from fading away, and appear as a second window.
        assertEquals(List.of(stage), FxToolkit.call(() -> List.copyOf(Window.getWindows())));
    }

    @Test
    void signingOutIsUnavailableWhileOperationRuns() throws Exception {
        signIn();
        var release = new CountDownLatch(1);

        FxToolkit.run(() -> navigator.context().operations().start(blockingTask(release), new SilentObserver<>()));
        assertTrue(FxToolkit.call(() -> signOutButton().isDisabled()));

        release.countDown();
        FxToolkit.await(() -> signOutButton().disabledProperty().map(disabled -> !disabled));
        assertFalse(FxToolkit.call(() -> signOutButton().isDisabled()));
    }

    private void restartWithAnimation() throws Exception {
        closeWindow();
        show(SessionNavigator::showStartup);
        assertTrue(isShowing("startup"));
    }

    private void assertLockedOut() throws Exception {
        assertTrue(accessStatus().startsWith("LOCKED OUT / "), accessStatus());
    }

    private void awaitScreen(String screen) throws Exception {
        FxToolkit.await(() -> stage.getScene().rootProperty().map(root -> root.getStyleClass().contains(screen)));
    }

    private boolean isShowing(String screen) throws Exception {
        return FxToolkit.call(() -> stage.getScene().getRoot().getStyleClass().contains(screen));
    }

    private void signIn() throws Exception {
        type(KeyCode.DIGIT0, KeyCode.DIGIT4, KeyCode.DIGIT5, KeyCode.DIGIT1);
        assertEquals("ACCESS GRANTED", accessStatus());
        awaitScreen("shell");
    }

    private static void type(KeyCode... keys) throws Exception {
        for (KeyCode key : keys) {
            FxToolkit.run(() -> new Robot().keyType(key));
        }
    }

    private List<Integer> awaitingSlots() throws Exception {
        List<Node> slots = ((Parent) find(".code-display")).getChildrenUnmodifiable();
        return FxToolkit.call(() -> IntStream.range(0, slots.size())
                .filter(i -> slots.get(i).getPseudoClassStates().contains(PseudoClass.getPseudoClass("awaiting")))
                .boxed()
                .toList());
    }

    private String accessStatus() throws Exception {
        return ((Label) find(".access-status")).getText();
    }

    private Node find(String selector) throws Exception {
        return FxToolkit.call(() -> stage.getScene().lookup(selector));
    }

    private TextField passphraseField() throws Exception {
        return (TextField) find(".password-field");
    }

    private Button signOutButton() {
        return button("#signOutButton");
    }

    private Button button(String selector) {
        return (Button) stage.getScene().lookup(selector);
    }

    private static OperationTask<Nothing> blockingTask(CountDownLatch release) {
        return new OperationTask<>(OperationType.VERIFICATION, _ -> {
            try {
                release.await();
            } catch (InterruptedException _) {
                Thread.currentThread().interrupt();
            }

            return new Nothing(0, 0);
        });
    }

    private record Nothing(int itemCount, long processedBytes) implements OperationOutcome {
    }
}
