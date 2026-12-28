package org.mbari.vars.annotation.ui.javafx.prefs;

import javafx.application.Platform;
import javafx.scene.control.ComboBox;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.mbari.vars.annotation.etc.rxjava.EventBus;
import org.mbari.vars.annotation.ui.javafx.MemPrefs;
import org.mbari.vars.annotation.ui.messages.ShowNonfatalErrorAlert;
import org.mbari.vars.annotation.ui.util.TextScale;

import java.util.List;
import java.util.ResourceBundle;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Supplier;
import java.util.prefs.BackingStoreException;
import java.util.prefs.Preferences;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Needs a display, so it only runs with <code>FXTESTS=true ./gradlew test</code> */
@EnabledIfEnvironmentVariable(named = "FXTESTS", matches = "true")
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
            var controller = new DisplaySettingsPaneController(ResourceBundle.getBundle("i18n"), new EventBus(), () -> prefs);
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

        assertEquals(150, TextScale.loadPercent(() -> prefs));
    }

    /** Settings are saved one tab after the other, so an exception would skip the tabs after this one */
    @Test
    public void failingToSaveShowsAnAlertAndDoesNotThrow() throws Exception {
        var readOnly = new MemPrefs(null, "", new AtomicReference<>()) {
            @Override
            public void flush() throws BackingStoreException {
                throw new BackingStoreException("read only");
            }
        };
        List<Supplier<Preferences>> stores = List.of(
                () -> readOnly,
                () -> {
                    throw new SecurityException("Could not open the preferences");
                });

        for (var store : stores) {
            var eventBus = new EventBus();
            var alerts = new CopyOnWriteArrayList<ShowNonfatalErrorAlert>();
            eventBus.toObserverable().ofType(ShowNonfatalErrorAlert.class).subscribe(alerts::add);

            CompletableFuture.runAsync(() -> {
                var controller = new DisplaySettingsPaneController(ResourceBundle.getBundle("i18n"), eventBus, store);
                controller.load();
                controller.save();
            }, Platform::runLater).get(5, TimeUnit.SECONDS);

            assertEquals(1, alerts.size());
        }
    }
}
