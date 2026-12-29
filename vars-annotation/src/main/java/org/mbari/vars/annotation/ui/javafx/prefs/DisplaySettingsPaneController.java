package org.mbari.vars.annotation.ui.javafx.prefs;

import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.Pane;
import javafx.util.StringConverter;
import org.mbari.vars.annotation.etc.jdk.Loggers;
import org.mbari.vars.annotation.etc.rxjava.EventBus;
import org.mbari.vars.annotation.ui.mediaplayers.SettingsPane;
import org.mbari.vars.annotation.ui.messages.ShowNonfatalErrorAlert;
import org.mbari.vars.annotation.ui.util.UiZoom;

import java.util.ResourceBundle;
import java.util.function.Supplier;
import java.util.prefs.BackingStoreException;
import java.util.prefs.Preferences;

/**
 * Settings for this computer's display. See {@link UiZoom}.
 */
public class DisplaySettingsPaneController implements SettingsPane {

    private final Loggers log = new Loggers(getClass());
    private final String name;
    private final ResourceBundle i18n;
    private final EventBus eventBus;
    private final Supplier<Preferences> prefs;
    private final GridPane root = new GridPane();
    private final ComboBox<Integer> zoomComboBox = new ComboBox<>();

    public DisplaySettingsPaneController(ResourceBundle i18n, EventBus eventBus) {
        this(i18n, eventBus, UiZoom::preferences);
    }

    DisplaySettingsPaneController(ResourceBundle i18n, EventBus eventBus, Supplier<Preferences> prefs) {
        this.i18n = i18n;
        this.eventBus = eventBus;
        this.name = i18n.getString("display.name");
        this.prefs = prefs;

        zoomComboBox.getItems().addAll(UiZoom.PRESETS);
        zoomComboBox.setConverter(new StringConverter<>() {
            @Override
            public String toString(Integer percent) {
                return percent == null ? "" : percent + "%";
            }

            @Override
            public Integer fromString(String s) {
                return Integer.valueOf(s.replace("%", "").trim());
            }
        });

        var note = new Label(i18n.getString("display.zoom.note"));
        note.setWrapText(true);

        root.setHgap(10);
        root.setVgap(10);
        root.add(new Label(i18n.getString("display.zoom")), 0, 0);
        root.add(zoomComboBox, 1, 0);
        root.add(note, 0, 1, 2, 1);
    }

    @Override
    public void load() {
        zoomComboBox.setValue(UiZoom.loadPercent(prefs));
    }

    /**
     * Tells the user if the interface size could not be saved. It doesn't throw, so the other tabs still get saved.
     */
    @Override
    public void save() {
        try {
            UiZoom.savePercent(prefs, zoomComboBox.getValue());
        }
        catch (BackingStoreException | RuntimeException e) {
            log.atWarn().withCause(e).log("Failed to save the interface size to preferences");
            eventBus.send(ShowNonfatalErrorAlert.from("display.zoom.save.error", e, i18n));
        }
    }

    @Override
    public String getName() {
        return name;
    }

    @Override
    public Pane getPane() {
        return root;
    }
}
