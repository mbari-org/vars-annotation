package org.mbari.vars.annotation.ui.javafx.prefs;

import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.Pane;
import javafx.util.StringConverter;
import org.mbari.vars.annotation.ui.mediaplayers.SettingsPane;
import org.mbari.vars.annotation.ui.util.TextScale;

import java.util.ResourceBundle;
import java.util.prefs.Preferences;

/**
 * Settings for this computer's display. See {@link TextScale}.
 */
public class DisplaySettingsPaneController implements SettingsPane {

    private final String name;
    private final Preferences prefs;
    private final GridPane root = new GridPane();
    private final ComboBox<Integer> textSizeComboBox = new ComboBox<>();

    public DisplaySettingsPaneController(ResourceBundle i18n) {
        this(i18n, TextScale.preferences());
    }

    DisplaySettingsPaneController(ResourceBundle i18n, Preferences prefs) {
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

    @Override
    public void save() {
        TextScale.savePercent(prefs, textSizeComboBox.getValue());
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
