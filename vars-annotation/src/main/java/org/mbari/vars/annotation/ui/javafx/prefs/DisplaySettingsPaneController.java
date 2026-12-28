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
import org.mbari.vars.annotation.ui.util.TextScale;

import java.util.ResourceBundle;
import java.util.function.Supplier;
import java.util.prefs.BackingStoreException;
import java.util.prefs.Preferences;

/**
 * Settings for this computer's display. See {@link TextScale}.
 */
public class DisplaySettingsPaneController implements SettingsPane {

    private final Loggers log = new Loggers(getClass());
    private final String name;
    private final ResourceBundle i18n;
    private final EventBus eventBus;
    private final Supplier<Preferences> prefs;
    private final GridPane root = new GridPane();
    private final ComboBox<Integer> textSizeComboBox = new ComboBox<>();

    public DisplaySettingsPaneController(ResourceBundle i18n, EventBus eventBus) {
        this(i18n, eventBus, TextScale::preferences);
    }

    DisplaySettingsPaneController(ResourceBundle i18n, EventBus eventBus, Supplier<Preferences> prefs) {
        this.i18n = i18n;
        this.eventBus = eventBus;
        this.name = i18n.getString("display.name");
        this.prefs = prefs;

        textSizeComboBox.getItems().addAll(TextScale.PRESETS);
        textSizeComboBox.setConverter(new StringConverter<>() {
            @Override
            public String toString(Integer percent) {
                return percent == null ? "" : percent + "%";
            }

            @Override
            public Integer fromString(String s) {
                return Integer.valueOf(s.replace("%", "").trim());
            }
        });

        var note = new Label(i18n.getString("display.textsize.note"));
        note.setWrapText(true);

        root.setHgap(10);
        root.setVgap(10);
        root.add(new Label(i18n.getString("display.textsize")), 0, 0);
        root.add(textSizeComboBox, 1, 0);
        root.add(note, 0, 1, 2, 1);
    }

    @Override
    public void load() {
        textSizeComboBox.setValue(TextScale.loadPercent(prefs));
    }

    /**
     * Tells the user if the text size could not be saved. It doesn't throw, so the other tabs still get saved.
     */
    @Override
    public void save() {
        try {
            TextScale.savePercent(prefs, textSizeComboBox.getValue());
        }
        catch (BackingStoreException | RuntimeException e) {
            log.atWarn().withCause(e).log("Failed to save the text size to preferences");
            eventBus.send(ShowNonfatalErrorAlert.from("display.textsize.save.error", e, i18n));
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
