package org.mbari.vars.annotation.ui.javafx.prefs;


import javafx.application.Platform;
import javafx.event.ActionEvent;
import javafx.scene.control.Alert;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.text.Text;
import org.mbari.vars.annotation.ui.UIToolBox;
import org.mbari.vars.annotation.ui.javafx.Icons;
import org.mbari.vars.annotation.ui.messages.ExitAppMsg;
import org.mbari.vars.annotation.ui.util.JFXUtilities;
import org.mbari.vars.annotation.ui.util.UiZoom;
import org.mbari.vars.annotation.util.AppRelauncher;

import java.text.MessageFormat;
import java.util.Optional;
import java.util.ResourceBundle;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

/**
 * @author Brian Schlining
 * @since 2017-08-09T12:50:00
 */
public class PreferencesDialogController {

    private static final int SAVE_TIMEOUT_SECONDS = 15;

    private final PreferencesPaneController paneController;
    private final UIToolBox toolBox;

    public PreferencesDialogController(UIToolBox toolBox) {
        this.toolBox = toolBox;
        paneController = new PreferencesPaneController(toolBox);
    }

    public void show() {
        paneController.load();
        ResourceBundle i18n = toolBox.getI18nBundle();
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle(i18n.getString("prefsdialog.title"));
        dialog.setHeaderText(i18n.getString("prefsdialog.header"));
//        Text settingsIcon = gf.createIcon(MaterialIcon.SETTINGS, "30px");
        Text settingsIcon = Icons.SETTINGS.standardSize();
        dialog.setGraphic(settingsIcon);
        dialog.getDialogPane()
                .getButtonTypes()
                .addAll(ButtonType.OK, ButtonType.CANCEL);
        dialog.getDialogPane()
                .setContent(paneController.getRoot());
        dialog.getDialogPane()
                .getStylesheets()
                .addAll(toolBox.getStylesheets());
        Optional<ButtonType> buttonType = dialog.showAndWait();
        buttonType.ifPresent(bt -> {
            if (bt == ButtonType.OK) {
                paneController.save();
                // After saving, so that exiting doesn't lose the settings on other tabs
                paneController.getInterfaceSizeNeedingRestart().ifPresent(this::offerRestart);
            }
        });
    }

    /**
     * The interface size is only read at startup. Lets the user apply the new one now or carry on.
     */
    private void offerRestart(int newPercent) {
        var i18n = toolBox.getI18nBundle();
        var canRestart = AppRelauncher.isSupported();
        var action = canRestart ? "restart" : "quit";

        var exit = new ButtonType(i18n.getString("display.zoom.restart.button." + action), ButtonBar.ButtonData.OK_DONE);
        var keep = new ButtonType(i18n.getString("display.zoom.restart.button.continue"), ButtonBar.ButtonData.CANCEL_CLOSE);
        var content = MessageFormat.format(i18n.getString("display.zoom.restart.content." + action),
                newPercent, UiZoom.current().percent());

        var alert = new Alert(Alert.AlertType.CONFIRMATION, content, exit, keep);
        alert.initOwner(toolBox.getPrimaryStage());
        alert.setTitle(i18n.getString("display.zoom.restart.title"));
        alert.setHeaderText(i18n.getString("display.zoom.restart.header"));
        alert.getDialogPane().getStylesheets().addAll(toolBox.getStylesheets());

        // Never blocks a restart for good, e.g. if the server doesn't respond
        var saved = paneController.saved().orTimeout(SAVE_TIMEOUT_SECONDS, TimeUnit.SECONDS);
        closeWhenSaved(alert, exit, saved,
                i18n.getString("display.zoom.restart.content.saving"),
                i18n.getString("display.zoom.restart.content.unsaved." + action));

        if (alert.showAndWait().orElse(keep) == exit) {
            toolBox.getEventBus().send(new ExitAppMsg(canRestart, "applying a new interface size"));
        }
    }

    /**
     * Keeps an alert open after its exit button is pressed until the settings are saved. If that fails,
     * it says so and pressing the button again exits anyway. The other button always works.
     */
    static void closeWhenSaved(Alert alert, ButtonType exit, CompletableFuture<Void> saved,
                               String savingText, String unsavedText) {
        var button = alert.getDialogPane().lookupButton(exit);
        button.addEventFilter(ActionEvent.ACTION, event -> {
            var alreadyTold = unsavedText.equals(alert.getContentText());
            if (alreadyTold || (saved.isDone() && !saved.isCompletedExceptionally())) {
                return;
            }
            event.consume();
            button.setDisable(true);
            setContentText(alert, savingText);
            saved.whenComplete((ignored, ex) -> Platform.runLater(() -> {
                if (!alert.isShowing()) {
                    return; // The user chose to continue instead
                }
                if (ex == null) {
                    alert.setResult(exit);
                    alert.close();
                }
                else {
                    button.setDisable(false);
                    setContentText(alert, unsavedText);
                }
            }));
        });
    }

    private static void setContentText(Alert alert, String text) {
        alert.setContentText(text);
        JFXUtilities.fitHeight(alert.getDialogPane());
    }
}
