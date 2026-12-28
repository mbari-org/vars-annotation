package org.mbari.vars.annotation.ui.util;

import javafx.scene.Node;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.SplitPane;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Region;
import javafx.scene.text.Font;
import org.mbari.vars.annotation.etc.jdk.Loggers;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;
import java.util.Locale;
import java.util.function.DoubleConsumer;
import java.util.function.Supplier;
import java.util.prefs.BackingStoreException;
import java.util.prefs.Preferences;
import java.util.regex.Pattern;

/**
 * The user's "Text size" setting, which enlarges the app's text and icons on large high-resolution
 * monitors. It's stored in the local Java preferences, not the user's remote ones, because the
 * right size depends on the monitor.
 * <p>
 * {@link #current()} is read once, so a new setting takes effect the next time the app starts. At
 * 100% nothing is changed: no stylesheet is added and every size is returned as is.
 */
public record TextScale(int percent) {

    public static final int DEFAULT_PERCENT = 100;
    public static final List<Integer> PRESETS = List.of(DEFAULT_PERCENT, 125, 150, 200);
    public static final String PREF_KEY = "text-size-percent";

    private static final Loggers log = new Loggers(TextScale.class);

    /** Stylesheets with fixed sizes, in the order they apply (the slider's is a user agent stylesheet). */
    private static final List<String> SCALED_STYLESHEETS = List.of("/css/controls/jfx-slider.css", "/css/annotation.css");
    private static final Pattern CSS_COMMENT = Pattern.compile("/\\*.*?\\*/", Pattern.DOTALL);
    private static final Pattern CSS_RULE = Pattern.compile("([^{}]+)\\{([^{}]*)}");
    private static final Pattern CSS_SIZE = Pattern.compile("(-fx-font-size|-fx-pref-width|-fx-pref-height)\\s*:\\s*([0-9.]+)(px|pt)?\\s*(?:;|$)");

    private static class Current {
        private static final TextScale INSTANCE = new TextScale(loadPercent(TextScale::preferences));
    }

    /**
     * @return The scale this run of the app started with
     */
    public static TextScale current() {
        return Current.INSTANCE;
    }

    /**
     * @return Where the setting is stored on this computer
     */
    public static Preferences preferences() {
        return Preferences.userNodeForPackage(TextScale.class);
    }

    /**
     * @param store Opens the preferences. Opening them can fail too, e.g. if access is denied.
     * @return The stored text size, or 100 if it's missing, unreadable or not one of {@link #PRESETS}
     */
    public static int loadPercent(Supplier<Preferences> store) {
        try {
            var value = store.get().get(PREF_KEY, null);
            if (value != null) {
                var percent = Integer.parseInt(value.trim());
                if (PRESETS.contains(percent)) {
                    return percent;
                }
                log.atWarn().log("Ignoring unsupported text size: " + value);
            }
        }
        catch (RuntimeException e) {
            log.atWarn().withCause(e).log("Failed to read the text size from preferences");
        }
        return DEFAULT_PERCENT;
    }

    /**
     * @throws BackingStoreException If the text size could not be written to disk. Putting a value in
     *      the preferences does not report that, only flushing them does.
     */
    public static void savePercent(Supplier<Preferences> store, int percent) throws BackingStoreException {
        if (!PRESETS.contains(percent)) {
            throw new IllegalArgumentException("Unsupported text size: " + percent);
        }
        var prefs = store.get();
        prefs.putInt(PREF_KEY, percent);
        prefs.flush();
    }

    public boolean isDefault() {
        return percent == DEFAULT_PERCENT;
    }

    public double scale(double size) {
        return isDefault() ? size : size * percent / 100D;
    }

    public int scale(int size) {
        return (int) Math.round(scale((double) size));
    }

    /**
     * The inverse of {@link #scale(int)}, to the nearest pixel
     */
    public int unscale(int size) {
        return isDefault() ? size : (int) Math.round(size * 100D / percent);
    }

    /**
     * @return The stylesheets to add after the app's own. Empty at 100%.
     */
    public List<String> stylesheets() {
        if (isDefault()) {
            return List.of();
        }
        var css = new StringBuilder(rootCss(Font.getDefault().getSize()));
        for (var resource : SCALED_STYLESHEETS) {
            css.append(scaledCss(readResource(resource)));
        }
        var encoded = Base64.getEncoder().encodeToString(css.toString().getBytes(StandardCharsets.UTF_8));
        return List.of("data:text/css;base64," + encoded);
    }

    /**
     * @param defaultFontSize The platform's default JavaFX font size. It's different on each OS.
     */
    String rootCss(double defaultFontSize) {
        return String.format(Locale.ROOT, ".root { -fx-font-size: %.2fpx; }%n", scale(defaultFontSize));
    }

    /**
     * Fixed sizes in a stylesheet don't follow the font size of the root. This generates rules that
     * have the same selectors but scaled sizes.
     */
    String scaledCss(String css) {
        var scaled = new StringBuilder();
        var rules = CSS_RULE.matcher(CSS_COMMENT.matcher(css).replaceAll(""));
        while (rules.find()) {
            var declarations = new StringBuilder();
            var sizes = CSS_SIZE.matcher(rules.group(2));
            while (sizes.find()) {
                var unit = sizes.group(3) == null ? "px" : sizes.group(3);
                declarations.append(String.format(Locale.ROOT, " %s: %.2f%s;",
                        sizes.group(1), scale(Double.parseDouble(sizes.group(2))), unit));
            }
            if (!declarations.isEmpty()) {
                scaled.append(rules.group(1).trim()).append(" {").append(declarations).append(" }\n");
            }
        }
        return scaled.toString();
    }

    private static String readResource(String name) {
        try (var in = TextScale.class.getResourceAsStream(name)) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
        catch (IOException e) {
            throw new UncheckedIOException("Failed to read " + name, e);
        }
    }

    /**
     * Scales the widths and heights that are hard-coded in a layout, usually an FXML file, so larger
     * text still fits. Call it once per layout.
     */
    public void scaleFixedSizes(Node node) {
        if (isDefault() || node == null) {
            return;
        }
        if (node instanceof Region region) {
            scaleFixedSize(region.getMinWidth(), region::setMinWidth);
            scaleFixedSize(region.getPrefWidth(), region::setPrefWidth);
            scaleFixedSize(region.getMaxWidth(), region::setMaxWidth);
            scaleFixedSize(region.getMinHeight(), region::setMinHeight);
            scaleFixedSize(region.getPrefHeight(), region::setPrefHeight);
            scaleFixedSize(region.getMaxHeight(), region::setMaxHeight);
        }
        switch (node) {
            case GridPane grid -> {
                for (var row : grid.getRowConstraints()) {
                    scaleFixedSize(row.getMinHeight(), row::setMinHeight);
                    scaleFixedSize(row.getPrefHeight(), row::setPrefHeight);
                    scaleFixedSize(row.getMaxHeight(), row::setMaxHeight);
                }
                for (var column : grid.getColumnConstraints()) {
                    scaleFixedSize(column.getMinWidth(), column::setMinWidth);
                    scaleFixedSize(column.getPrefWidth(), column::setPrefWidth);
                    scaleFixedSize(column.getMaxWidth(), column::setMaxWidth);
                }
                grid.getChildren().forEach(this::scaleFixedSizes);
            }
            case Pane pane -> pane.getChildren().forEach(this::scaleFixedSizes);
            case ScrollPane scrollPane -> scaleFixedSizes(scrollPane.getContent());
            case SplitPane splitPane -> splitPane.getItems().forEach(this::scaleFixedSizes);
            default -> { }
        }
    }

    /** Leaves alone sizes that are computed (negative), zero or unlimited */
    private void scaleFixedSize(double size, DoubleConsumer setter) {
        if (size > 0 && size < Double.MAX_VALUE) {
            setter.accept(scale(size));
        }
    }

    /**
     * @return A view of an icon that's an image, instead of one from an icon font
     */
    public ImageView icon(Image image) {
        var imageView = new ImageView(image);
        if (!isDefault()) {
            imageView.setFitWidth(scale(image.getWidth()));
            imageView.setPreserveRatio(true);
        }
        return imageView;
    }
}
