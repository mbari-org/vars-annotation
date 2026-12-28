package org.mbari.vars.annotation.ui.javafx.prefs;

import javafx.geometry.Insets;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.layout.Pane;
import javafx.stage.Screen;
import org.mbari.vars.annotation.ui.UIToolBox;
import org.mbari.vars.annotation.ui.javafx.mlstage.MLSettingsPaneController;
import org.mbari.vars.annotation.ui.javafx.raziel.RazielSettingsPaneController;
import org.mbari.vars.annotation.ui.mediaplayers.MediaPlayers;
import org.mbari.vars.annotation.ui.mediaplayers.SettingsPane;
import org.mbari.vars.annotation.ui.util.TextScale;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * @author Brian Schlining
 * @since 2017-08-08T16:25:00
 */
public class PreferencesPaneController implements IPrefs {

    private TabPane root;
    private final UIToolBox toolBox;
    private final List<IPrefs> prefs = new ArrayList<>();

    public PreferencesPaneController(UIToolBox toolBox) {
        this.toolBox = toolBox;
    }

    public TabPane getRoot() {
        if (root == null) {
            root = new TabPane();
            setPrefSize();
            addTab(RazielSettingsPaneController.newInstance());
            addTab(new DisplaySettingsPaneController(toolBox.getI18nBundle(), toolBox.getEventBus()));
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
        tab.setContent(TextScale.current().isDefault() ? controller.getPane() : scrollable(controller.getPane()));
        root.getTabs().add(tab);
        controller.getPane().setPadding(new Insets(20));
        prefs.add(controller);
    }

    /**
     * Larger text needs a larger dialog, but it must still fit on the screen with its header and buttons
     */
    private void setPrefSize() {
        var scale = TextScale.current();
        var width = scale.scale(600D);
        var height = scale.scale(600D);
        if (!scale.isDefault()) {
            var screen = Screen.getPrimary().getVisualBounds();
            width = Math.min(width, screen.getWidth() - scale.scale(50D));
            height = Math.min(height, screen.getHeight() - scale.scale(200D));
        }
        root.setPrefSize(width, height);
    }

    private static ScrollPane scrollable(Pane pane) {
        var scrollPane = new ScrollPane(pane);
        scrollPane.setFitToWidth(true);
        return scrollPane;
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

}
