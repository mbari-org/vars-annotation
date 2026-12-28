package org.mbari.vars.annotation.ui.javafx.prefs;

import javafx.application.Platform;
import javafx.scene.control.ComboBox;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.mbari.vars.annotation.ui.javafx.MemPrefs;
import org.mbari.vars.annotation.ui.util.TextScale;

import java.util.ResourceBundle;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;

public class DisplaySettingsPaneControllerTest {

    @BeforeAll
    public static void initJavaFx() {
        try {
            Platform.startup(() -> {});
        }
        catch (IllegalStateException e) {
            // Toolkit already running
        }
    }

    @Test
    public void showsAndSavesTheTextSize() throws Exception {
        var prefs = new MemPrefs(null, "", new AtomicReference<>());
        prefs.put(TextScale.PREF_KEY, "not a number");

        CompletableFuture.runAsync(() -> {
            var controller = new DisplaySettingsPaneController(ResourceBundle.getBundle("i18n"), prefs);
            @SuppressWarnings("unchecked")
            var comboBox = (ComboBox<Integer>) controller.getPane().getChildren().stream()
                    .filter(ComboBox.class::isInstance)
                    .findFirst()
                    .orElseThrow();

            controller.load();
            assertEquals(100, comboBox.getValue());
            assertEquals(TextScale.PRESETS, comboBox.getItems());

            comboBox.setValue(150);
            controller.save();
        }, Platform::runLater).get(5, TimeUnit.SECONDS);

        assertEquals(150, TextScale.loadPercent(prefs));
    }
}
