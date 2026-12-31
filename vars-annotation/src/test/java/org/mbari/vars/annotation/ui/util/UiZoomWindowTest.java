package org.mbari.vars.annotation.ui.util;

import javafx.application.Platform;
import javafx.collections.ListChangeListener;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Dialog;
import javafx.scene.control.PopupControl;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.stage.Screen;
import javafx.stage.Stage;
import javafx.stage.Window;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import java.util.ResourceBundle;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Opens windows, so it only runs with <code>FXTESTS=true ./gradlew test</code>. To run it without a
 * display also set <code>JAVA_TOOL_OPTIONS="-Dglass.platform=Headless -Dprism.order=sw"</code>
 */
@EnabledIfEnvironmentVariable(named = "FXTESTS", matches = "true")
public class UiZoomWindowTest {

    private final ListChangeListener<Window> listener = new UiZoom(150).windowListener();
    private Stage stage;
    private final ComboBox<String> comboBox = onFx(() -> new ComboBox<>());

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

    private static <T> T onFx(Callable<T> callable) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                return callable.call();
            }
            catch (Exception e) {
                throw new CompletionException(e);
            }
        }, Platform::runLater).orTimeout(10, TimeUnit.SECONDS).join();
    }

    @BeforeEach
    public void open() {
        onFx(() -> {
            Window.getWindows().addListener(listener);
            comboBox.getItems().addAll("Aegina", "Solmissus");
            comboBox.setPrefWidth(200);
            comboBox.setMaxWidth(200);
            stage = new Stage();
            stage.setScene(new Scene(new StackPane(comboBox)));
            stage.setX(100);
            stage.setY(100);
            stage.setWidth(600);
            stage.setHeight(400);
            stage.show();
            return null;
        });
        onFx(() -> null); // Let it be laid out
    }

    @AfterEach
    public void close() {
        onFx(() -> {
            stage.hide();
            Window.getWindows().removeListener(listener);
            return null;
        });
    }

    private Dialog<ButtonType> dialog(double contentHeight) {
        var content = new Region();
        content.setPrefSize(200, contentHeight);
        var dialog = new Dialog<ButtonType>();
        dialog.getDialogPane().getButtonTypes().add(ButtonType.OK);
        dialog.getDialogPane().setContent(content);
        dialog.initOwner(stage);
        return dialog;
    }

    @Test
    public void contentsAreEnlargedButTheWindowIsNot() {
        onFx(() -> {
            assertEquals(600, stage.getWidth());
            var onScreen = comboBox.localToScreen(comboBox.getBoundsInLocal());
            assertEquals(300, onScreen.getWidth(), 5);
            return null;
        });
    }

    @Test
    public void comboBoxPopupIsAsWideAsTheComboBox() {
        onFx(() -> {
            comboBox.show();
            return null;
        });
        onFx(() -> {
            var popup = Window.getWindows().stream()
                    .filter(PopupControl.class::isInstance)
                    .map(PopupControl.class::cast)
                    .findFirst()
                    .orElseThrow();
            // Not the width of the popup, that includes the list's shadow
            var list = (Region) popup.getSkin().getNode();
            assertEquals(300, list.getWidth(), 5);
            comboBox.hide();
            return null;
        });
    }

    @Test
    public void dialogsCanBeReopenedAndAreCentered() {
        var dialog = onFx(() -> dialog(100));
        for (var i = 0; i < 3; i++) {
            onFx(() -> {
                dialog.show();
                return null;
            });
            onFx(() -> {
                var pane = dialog.getDialogPane();
                var zoomPane = assertInstanceOf(UiZoom.ZoomPane.class, pane.getScene().getRoot());
                assertSame(pane, zoomPane.getContent());
                // Once, or the colors of the dialog's own stylesheets are not found
                assertEquals(1, pane.getStyleClass().stream().filter("root"::equals).count());
                assertEquals(pane.getWidth() * 1.5, pane.getScene().getWidth(), 1);
                assertEquals(stage.getX() + stage.getWidth() / 2, dialog.getX() + dialog.getWidth() / 2, 2);
                dialog.hide();
                return null;
            });
        }
    }

    @Test
    public void dialogsAreZoomedLessIfTheyWouldNotFitOnTheScreen() {
        var screenHeight = Screen.getPrimary().getVisualBounds().getHeight();
        var dialog = onFx(() -> dialog(screenHeight * 0.75));
        onFx(() -> {
            dialog.show();
            return null;
        });
        onFx(() -> {
            var zoomPane = (UiZoom.ZoomPane) dialog.getDialogPane().getScene().getRoot();
            assertTrue(zoomPane.getFactor() >= 1 && zoomPane.getFactor() < 1.5, "factor " + zoomPane.getFactor());
            assertTrue(dialog.getHeight() <= screenHeight, "height " + dialog.getHeight());
            dialog.hide();
            return null;
        });
    }

    @Test
    public void dialogsAreReducedWithTheRestOfTheInterface() {
        onFx(() -> {
            Window.getWindows().removeListener(listener);
            return null;
        });
        for (var percent : UiZoom.PRESETS.stream().filter(p -> p < UiZoom.DEFAULT_PERCENT).toList()) {
            var zoomListener = new UiZoom(percent).windowListener();
            var dialog = onFx(() -> {
                Window.getWindows().addListener(zoomListener);
                var d = dialog(100);
                d.show();
                return d;
            });
            try {
                onFx(() -> {
                    var zoomPane = (UiZoom.ZoomPane) dialog.getDialogPane().getScene().getRoot();
                    assertEquals(percent / 100D, zoomPane.getFactor(), 0.001);
                    return null;
                });
            }
            finally {
                onFx(() -> {
                    dialog.hide();
                    Window.getWindows().removeListener(zoomListener);
                    return null;
                });
            }
        }
    }

    /** The text of an alert wraps, so its height depends on its width */
    @Test
    public void buttonsOfAlertsAreVisible() {
        var i18n = ResourceBundle.getBundle("i18n");
        onFx(() -> {
            Window.getWindows().removeListener(listener);
            return null;
        });
        for (var percent : UiZoom.PRESETS) {
            var zoomListener = new UiZoom(percent).windowListener();
            var alert = onFx(() -> {
                if (percent != UiZoom.DEFAULT_PERCENT) { // Nothing is installed at 100%
                    Window.getWindows().addListener(zoomListener);
                }
                var a = new Alert(Alert.AlertType.CONFIRMATION, i18n.getString("display.zoom.restart.content.restart"),
                        ButtonType.OK, ButtonType.CANCEL);
                a.initOwner(stage);
                a.setHeaderText(i18n.getString("display.zoom.restart.header"));
                a.getDialogPane().getStylesheets().add(getClass().getResource("/css/annotation.css").toExternalForm());
                a.show();
                return a;
            });
            try {
                assertContentsFit(alert, percent + "%");
                onFx(() -> {
                    alert.setContentText(i18n.getString("display.zoom.restart.content.unsaved.restart").repeat(2));
                    JFXUtilities.fitHeight(alert.getDialogPane());
                    return null;
                });
                assertContentsFit(alert, percent + "% with a longer text");
            }
            finally {
                onFx(() -> {
                    alert.close();
                    Window.getWindows().removeListener(zoomListener);
                    return null;
                });
            }
        }
    }

    private static void assertContentsFit(Alert alert, String message) {
        onFx(() -> null); // Let it be laid out
        onFx(() -> {
            var pane = alert.getDialogPane();
            var scene = pane.getScene();
            var button = pane.lookupButton(ButtonType.OK);
            var bounds = button.localToScene(button.getBoundsInLocal());
            var text = (Region) pane.lookup(".content");
            var details = message + ": button " + bounds + " in a scene of " + scene.getWidth() + " x " + scene.getHeight()
                    + ", text height " + text.getHeight() + " of " + text.prefHeight(text.getWidth());
            assertTrue(bounds.getMaxY() <= scene.getHeight() + 1 && bounds.getMaxX() <= scene.getWidth() + 1, details);
            assertTrue(text.getHeight() >= text.prefHeight(text.getWidth()) - 1, details);
            return null;
        });
    }
}
