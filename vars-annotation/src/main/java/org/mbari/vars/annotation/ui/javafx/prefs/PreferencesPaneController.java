package org.mbari.vars.annotation.ui.javafx.prefs;

import javafx.geometry.Insets;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import org.mbari.vars.annotation.ui.UIToolBox;
import org.mbari.vars.annotation.ui.javafx.mlstage.MLSettingsPaneController;
import org.mbari.vars.annotation.ui.javafx.raziel.RazielSettingsPaneController;
import org.mbari.vars.annotation.ui.mediaplayers.MediaPlayers;
import org.mbari.vars.annotation.ui.mediaplayers.SettingsPane;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.OptionalInt;
import java.util.concurrent.CompletableFuture;

/**
 * @author Brian Schlining
 * @since 2017-08-08T16:25:00
 */
public class PreferencesPaneController implements IPrefs {

    private TabPane root;
    private final UIToolBox toolBox;
    private final List<IPrefs> prefs = new ArrayList<>();
    private final DisplaySettingsPaneController displaySettings;

    public PreferencesPaneController(UIToolBox toolBox) {
        this.toolBox = toolBox;
        displaySettings = new DisplaySettingsPaneController(toolBox.getI18nBundle(), toolBox.getEventBus());
    }

    public TabPane getRoot() {
        if (root == null) {
            root = new TabPane();
            root.setPrefSize(600, 600);
            addTab(RazielSettingsPaneController.newInstance());
            addTab(displaySettings);
//            addTab(LocalizationSettingsPaneController.newInstance(toolBox));
            addTab(MLSettingsPaneController.newInstance());
            loadMediaControlsSettingsPanes();
            // Last, where users conventionally look for "About"
            addTab(new AboutPaneController(toolBox));
        }
        return root;
    }

    private void addTab(SettingsPane controller) {
        var tab = new Tab(controller.getName());
        tab.setClosable(false);
        tab.setContent(controller.getPane());
        root.getTabs().add(tab);
        controller.getPane().setPadding(new Insets(20));
        prefs.add(controller);
    }

    private void loadMediaControlsSettingsPanes() {
        MediaPlayers mediaPlayers = new MediaPlayers(toolBox);
        List<SettingsPane> settingsPanes = mediaPlayers.getSettingsPanes();
        settingsPanes.stream()
                .filter(Objects::nonNull)
                .forEach(this::addTab);
    }

    /**
     * Loads prefs for each tab
     */
    @Override
    public void load() {
        getRoot(); // Loads preferences panes
        prefs.forEach(IPrefs::load);
    }

    /**
     * Saves prefs for each time
     */
    @Override
    public void save() {
        getRoot(); // Loads preferences panes
        prefs.forEach(IPrefs::save);
    }

    @Override
    public CompletableFuture<Void> saved() {
        return CompletableFuture.allOf(prefs.stream()
                .map(IPrefs::saved)
                .toArray(CompletableFuture[]::new));
    }

    /**
     * @return The interface size that was just saved, if it takes a restart to apply it
     */
    OptionalInt getInterfaceSizeNeedingRestart() {
        return displaySettings.getPercentNeedingRestart();
    }

}
