package org.mbari.vars.annotation.ui.util;

import javafx.collections.ListChangeListener;
import javafx.embed.swing.SwingNode;
import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.ComboBoxBase;
import javafx.scene.control.DialogPane;
import javafx.scene.control.PopupControl;
import javafx.scene.control.SplitPane;
import javafx.scene.layout.Region;
import javafx.scene.text.Font;
import javafx.scene.transform.Scale;
import javafx.stage.Screen;
import javafx.stage.Stage;
import javafx.stage.Window;
import javafx.stage.WindowEvent;
import org.mbari.vars.annotation.etc.jdk.Loggers;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;
import java.util.prefs.BackingStoreException;
import java.util.prefs.Preferences;

/**
 * Enlarges the whole user interface, for high-resolution monitors and for accessibility, or reduces
 * it to fit more on a small screen.
 * <p>
 * {@link #install()} listens for windows being opened and puts the contents of each one inside a
 * node that scales it. Layouts, fonts, icons and the Swing table keep using their normal sizes, so
 * code elsewhere doesn't need to know about the zoom. The exceptions are:
 * <ul>
 *     <li>Don't cast <code>scene.getRoot()</code>. It's the scaling node while a window is open.</li>
 *     <li>Sizes of a window or of the screen are not zoomed but sizes of nodes are. Multiply a
 *     node's size by {@link #factor()} before mixing the two.</li>
 *     <li>Popups are windows of their own that JavaFX sizes from their contents, so they can't be
 *     wrapped. Their text is resized with CSS instead.</li>
 * </ul>
 * The setting is stored in the local Java preferences, not the user's remote ones, because the right
 * size depends on the monitor. It's read once, so a change takes effect the next time the app starts.
 * At 100% nothing is installed.
 */
public record UiZoom(int percent) {

    public static final int DEFAULT_PERCENT = 100;
    public static final List<Integer> PRESETS = List.of(75, 90, DEFAULT_PERCENT, 110, 125, 150, 175, 200);
    public static final String PREF_KEY = "ui-zoom-percent";

    /**
     * Rendering at a higher resolution keeps the Swing table sharp, but memory use grows with the
     * square of the scale.
     */
    private static final double MAX_RENDER_SCALE = 3;

    private static final Loggers log = new Loggers(UiZoom.class);
    private static boolean installed = false;

    private static class Current {
        private static final UiZoom INSTANCE = new UiZoom(loadPercent(UiZoom::preferences));
    }

    /**
     * @return The zoom this run of the app started with
     */
    public static UiZoom current() {
        return Current.INSTANCE;
    }

    /**
     * @return Where the setting is stored on this computer
     */
    public static Preferences preferences() {
        return Preferences.userNodeForPackage(UiZoom.class);
    }

    /**
     * @param store Opens the preferences. Opening them can fail too, e.g. if access is denied.
     * @return The stored zoom, or 100 if it's missing, unreadable or not one of {@link #PRESETS}
     */
    public static int loadPercent(Supplier<Preferences> store) {
        try {
            var value = store.get().get(PREF_KEY, null);
            if (value != null) {
                var percent = Integer.parseInt(value.trim());
                if (PRESETS.contains(percent)) {
                    return percent;
                }
                log.atWarn().log("Ignoring unsupported interface size: " + value);
            }
        }
        catch (RuntimeException e) {
            log.atWarn().withCause(e).log("Failed to read the interface size from preferences");
        }
        return DEFAULT_PERCENT;
    }

    /**
     * @throws BackingStoreException If the zoom could not be written to disk. Putting a value in
     *      the preferences does not report that, only flushing them does.
     */
    public static void savePercent(Supplier<Preferences> store, int percent) throws BackingStoreException {
        if (!PRESETS.contains(percent)) {
            throw new IllegalArgumentException("Unsupported interface size: " + percent);
        }
        var prefs = store.get();
        prefs.putInt(PREF_KEY, percent);
        prefs.flush();
    }

    public boolean isDefault() {
        return percent == DEFAULT_PERCENT;
    }

    public double factor() {
        return percent / 100D;
    }

    /**
     * Zooms every window that is opened from now on. Call it on the JavaFX thread before showing the
     * first one. Only the first call has an effect.
     */
    public void install() {
        if (installed || isDefault()) {
            return;
        }
        installed = true;
        log.atInfo().log("Showing the user interface at " + percent + "%");
        Window.getWindows().addListener(windowListener());
    }

    ListChangeListener<Window> windowListener() {
        // A window is added after its scene is set but before JavaFX sizes it to fit the scene
        return c -> {
            while (c.next()) {
                c.getAddedSubList().forEach(this::opened);
                c.getRemoved().forEach(this::closed);
            }
        };
    }

    private void opened(Window window) {
        if (window instanceof PopupControl popup) {
            widenComboBoxPopup(popup);
        }
        else if (window instanceof Stage stage && stage.getScene() != null) {
            zoom(stage, stage.getScene());
        }
    }

    private void closed(Window window) {
        // A Dialog makes its pane the scene's root again each time it's shown, which fails if the
        // pane still has a parent.
        if (window instanceof Stage stage
                && stage.getScene() != null
                && stage.getScene().getRoot() instanceof ZoomPane zoomPane
                && zoomPane.content instanceof DialogPane dialogPane) {
            zoomPane.release();
            stage.getScene().setRoot(dialogPane);
        }
    }

    private void zoom(Stage stage, Scene scene) {
        var root = scene.getRoot();
        if (root instanceof ZoomPane) {
            return; // Shown before
        }

        // A dialog bound to its owner's stylesheets already has this one
        var stylesheet = popupStylesheet(Font.getDefault().getSize());
        if (!scene.getStylesheets().contains(stylesheet)) {
            scene.getStylesheets().add(stylesheet);
        }

        var isDialog = root instanceof DialogPane;
        scene.setRoot(new Group()); // A scene's root can't be given a parent
        var zoomPane = new ZoomPane(root, factor(), true);
        scene.setRoot(zoomPane);
        if (isDialog) {
            zoomPane.setFactor(factorThatFits(zoomPane, screenOf(stage)));
            centerOnOwnerWhenShown(stage);
        }
        if (containsSwing(root)) {
            // Swing draws into an image at the window's render scale. The default would be stretched.
            var factor = factor();
            stage.renderScaleXProperty().bind(stage.outputScaleXProperty().map(s -> renderScale(s.doubleValue(), factor)));
            stage.renderScaleYProperty().bind(stage.outputScaleYProperty().map(s -> renderScale(s.doubleValue(), factor)));
        }
    }

    static double renderScale(double outputScale, double factor) {
        return Math.max(outputScale, Math.min(outputScale * factor, MAX_RENDER_SCALE));
    }

    /**
     * A dialog can't always be resized, so one that's too large for the screen would have buttons that
     * can't be reached. Enlarge it less instead, but don't go below its normal size
     * unless that's what the user chose.
     */
    private double factorThatFits(ZoomPane zoomPane, Screen screen) {
        zoomPane.applyCss();
        var bounds = screen.getVisualBounds();
        var titleBar = 40;
        var width = zoomPane.content.prefWidth(-1);
        var height = zoomPane.content.prefHeight(width);
        var largest = Math.min(bounds.getWidth() / width, (bounds.getHeight() - titleBar) / height);
        return Math.min(factor(), Math.max(1, largest));
    }

    private static Screen screenOf(Stage stage) {
        var window = stage.getOwner() == null ? stage : stage.getOwner();
        if (Double.isNaN(window.getX()) || Double.isNaN(window.getY())) {
            return Screen.getPrimary();
        }
        var width = Double.isNaN(window.getWidth()) ? 1 : Math.max(1, window.getWidth());
        var height = Double.isNaN(window.getHeight()) ? 1 : Math.max(1, window.getHeight());
        return Screen.getScreensForRectangle(window.getX(), window.getY(), width, height)
                .stream()
                .findFirst()
                .orElseGet(Screen::getPrimary);
    }

    /**
     * JavaFX centers a dialog on its owner using the size of the dialog before it was zoomed. Only
     * needed the first time, after that a dialog opens where it was last.
     */
    private static void centerOnOwnerWhenShown(Stage stage) {
        var key = UiZoom.class.getName() + ".centered";
        if (stage.getOwner() == null || stage.getProperties().putIfAbsent(key, true) != null) {
            return;
        }
        stage.addEventHandler(WindowEvent.WINDOW_SHOWN, e -> {
            if (stage.getProperties().put(key, false) != Boolean.TRUE) {
                return;
            }
            var owner = stage.getOwner();
            var screen = screenOf(stage).getVisualBounds();
            var x = owner.getX() + (owner.getWidth() - stage.getWidth()) / 2;
            var y = owner.getY() + (owner.getHeight() - stage.getHeight()) / 2;
            stage.setX(Math.max(screen.getMinX(), Math.min(x, screen.getMaxX() - stage.getWidth())));
            stage.setY(Math.max(screen.getMinY(), Math.min(y, screen.getMaxY() - stage.getHeight())));
        });
    }

    /**
     * A combo box makes its popup as wide as itself, but doesn't know that it's shown zoomed
     */
    private void widenComboBoxPopup(PopupControl popup) {
        if (popup.getStyleableParent() instanceof ComboBoxBase<?> comboBox
                && popup.getSkin() != null
                && popup.getSkin().getNode() instanceof Region list) {
            list.setMinWidth(comboBox.getWidth() * factor());
        }
    }

    /**
     * @param defaultFontSize The platform's default JavaFX font size. It's different on each OS.
     */
    String popupStylesheet(double defaultFontSize) {
        var css = popupRule(".context-menu, .combo-box-popup, .date-picker-popup", defaultFontSize, "px")
                + popupRule(".tooltip", defaultFontSize * 0.85, "px") // As in JavaFX's own stylesheet
                + popupRule(".tooltip-combobox", 20, "pt")            // As in annotation.css
                + popupRule(".jfx-slider .slider-value", 10, "px");  // As in jfx-slider.css
        return "data:text/css;base64,"
                + Base64.getEncoder().encodeToString(css.getBytes(StandardCharsets.UTF_8));
    }

    private String popupRule(String selector, double fontSize, String unit) {
        return String.format(Locale.ROOT, "%s { -fx-font-size: %.2f%s; }%n", selector, fontSize * factor(), unit);
    }

    /**
     * Zooms contents that the window listener can't, i.e. those of a popup made by the app
     */
    public Node zoom(Region content) {
        return isDefault() ? content : new ZoomPane(content, factor(), false);
    }

    /** SplitPane needs a special case since its items aren't its children until it has been shown */
    private static boolean containsSwing(Node node) {
        return switch (node) {
            case SwingNode ignored -> true;
            case SplitPane splitPane -> splitPane.getItems().stream().anyMatch(UiZoom::containsSwing);
            case Parent parent -> parent.getChildrenUnmodifiable().stream().anyMatch(UiZoom::containsSwing);
            case null, default -> false;
        };
    }

    /**
     * Shows its content zoomed. The content is laid out in the space that's available at its normal size.
     */
    static final class ZoomPane extends Region {
        private static final String ROOT_STYLE_CLASS = "root";
        private final Parent content;
        private final Scale scale = new Scale();

        ZoomPane(Parent content, double factor, boolean wasRoot) {
            this.content = content;
            content.getTransforms().add(scale);
            if (wasRoot) {
                // JavaFX removes this style class from a former root. Stylesheets that belong to the
                // content, like a dialog's, still need it to find the colors they define for .root
                content.getStyleClass().add(ROOT_STYLE_CLASS);
            }
            getChildren().add(content);
            setFactor(factor);
        }

        void setFactor(double factor) {
            scale.setX(factor);
            scale.setY(factor);
            requestLayout();
        }

        double getFactor() {
            return scale.getX();
        }

        Parent getContent() {
            return content;
        }

        void release() {
            content.getTransforms().remove(scale);
            content.getStyleClass().remove(ROOT_STYLE_CLASS); // The scene adds its own
            getChildren().clear();
        }

        private double unzoom(double size) {
            return size < 0 ? size : size / getFactor(); // Negative means "not given"
        }

        @Override
        protected double computeMinWidth(double height) {
            return content.minWidth(unzoom(height)) * getFactor();
        }

        @Override
        protected double computeMinHeight(double width) {
            return content.minHeight(unzoom(width)) * getFactor();
        }

        @Override
        protected double computePrefWidth(double height) {
            return content.prefWidth(unzoom(height)) * getFactor();
        }

        /**
         * A window asks for the height without giving a width. For a dialog that's the height its text
         * would have if it didn't wrap, which cuts off the bottom of the dialog, where its buttons are.
         */
        @Override
        protected double computePrefHeight(double width) {
            var contentWidth = width < 0 ? content.prefWidth(-1) : unzoom(width);
            return content.prefHeight(contentWidth) * getFactor();
        }

        @Override
        protected void layoutChildren() {
            var height = getHeight() / getFactor();
            if (content instanceof DialogPane dialogPane) {
                // It resizes itself to the height of its scene, which is zoomed. If enlarged, its buttons
                // would end up below the window. If reduced, its text would be cut off. Only limited
                // during layout, or it couldn't ask for another height later.
                var width = getWidth() / getFactor();
                var minHeight = dialogPane.getMinHeight();
                var maxHeight = dialogPane.getMaxHeight();
                dialogPane.setMinHeight(Math.max(dialogPane.minHeight(width), height));
                dialogPane.setMaxHeight(height);
                dialogPane.resizeRelocate(0, 0, width, height);
                dialogPane.layout();
                dialogPane.setMinHeight(minHeight);
                dialogPane.setMaxHeight(maxHeight);
            }
            else {
                content.resizeRelocate(0, 0, getWidth() / getFactor(), height);
            }
        }
    }
}
