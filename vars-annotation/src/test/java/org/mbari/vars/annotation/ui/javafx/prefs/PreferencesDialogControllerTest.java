package org.mbari.vars.annotation.ui.javafx.prefs;

import javafx.application.Platform;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

/** Needs a display, so it only runs with <code>FXTESTS=true ./gradlew test</code> */
@EnabledIfEnvironmentVariable(named = "FXTESTS", matches = "true")
public class PreferencesDialogControllerTest {

    private static final ButtonType EXIT = ButtonType.OK;
    private final CompletableFuture<Void> saved = new CompletableFuture<>();
    private Alert alert;

    @BeforeAll
    public static void initJavaFx() {
        try {
            Platform.startup(() -> {});
        }
        catch (IllegalStateException e) {
            // Toolkit already running
        }
        Platform.setImplicitExit(false);
    }

    private static void onFx(Runnable runnable) throws Exception {
        CompletableFuture.runAsync(runnable, Platform::runLater).get(5, TimeUnit.SECONDS);
    }

    @BeforeEach
    public void showAlert() throws Exception {
        onFx(() -> {
            alert = new Alert(Alert.AlertType.CONFIRMATION, "question", EXIT, ButtonType.CANCEL);
            PreferencesDialogController.closeWhenSaved(alert, EXIT, saved, "saving", "unsaved");
            alert.show();
        });
    }

    @AfterEach
    public void closeAlert() throws Exception {
        onFx(alert::close);
    }

    private void press(ButtonType type) {
        ((Button) alert.getDialogPane().lookupButton(type)).fire();
    }

    @Test
    public void exitsAtOnceIfAlreadySaved() throws Exception {
        saved.complete(null);
        onFx(() -> {
            press(EXIT);
            assertFalse(alert.isShowing());
            assertEquals(EXIT, alert.getResult());
        });
    }

    @Test
    public void waitsUntilSaved() throws Exception {
        onFx(() -> {
            press(EXIT);
            assertTrue(alert.isShowing());
            assertEquals("saving", alert.getContentText());
        });
        saved.complete(null);
        onFx(() -> {
            assertFalse(alert.isShowing());
            assertEquals(EXIT, alert.getResult());
        });
    }

    @Test
    public void tellsTheUserIfSavingFailedThenExitsAnyway() throws Exception {
        onFx(() -> press(EXIT));
        saved.completeExceptionally(new IllegalStateException("rejected"));
        onFx(() -> {
            assertTrue(alert.isShowing());
            assertEquals("unsaved", alert.getContentText());
            press(EXIT);
            assertFalse(alert.isShowing());
            assertEquals(EXIT, alert.getResult());
        });
    }

    @Test
    public void canContinueWhileSaving() throws Exception {
        onFx(() -> {
            press(EXIT);
            press(ButtonType.CANCEL);
            assertFalse(alert.isShowing());
        });
        saved.complete(null);
        onFx(() -> assertEquals(ButtonType.CANCEL, alert.getResult()));
    }
}
