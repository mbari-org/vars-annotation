package org.mbari.vars.annotation.ui.util;

import org.junit.jupiter.api.Test;
import org.mbari.vars.annotation.ui.javafx.MemPrefs;

import java.util.concurrent.atomic.AtomicReference;
import java.util.prefs.BackingStoreException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class TextScaleTest {

    private final MemPrefs prefs = new MemPrefs(null, "", new AtomicReference<>());

    @Test
    public void defaultsTo100() {
        assertEquals(100, TextScale.loadPercent(() -> prefs));
    }

    @Test
    public void savedPresetsAreReadBack() throws Exception {
        for (var percent : TextScale.PRESETS) {
            TextScale.savePercent(() -> prefs, percent);
            assertEquals(percent, TextScale.loadPercent(() -> prefs));
        }
    }

    @Test
    public void unusableStoredValuesFallBackTo100() {
        for (var value : new String[] {"", "abc", "1.5", "0", "-150", "99", "175", "201", "99999999999"}) {
            prefs.put(TextScale.PREF_KEY, value);
            assertEquals(100, TextScale.loadPercent(() -> prefs), "stored value '" + value + "'");
        }
    }

    @Test
    public void unreadablePreferencesFallBackTo100() throws Exception {
        var removed = prefs.node("removed");
        removed.removeNode(); // Every read now throws IllegalStateException
        assertEquals(100, TextScale.loadPercent(() -> removed));
    }

    @Test
    public void preferencesThatCannotBeOpenedFallBackTo100() {
        assertEquals(100, TextScale.loadPercent(() -> {
            throw new SecurityException("Could not open the preferences");
        }));
    }

    @Test
    public void failingToWriteIsReported() {
        var readOnly = new MemPrefs(null, "", new AtomicReference<>()) {
            @Override
            public void flush() throws BackingStoreException {
                throw new BackingStoreException("read only");
            }
        };
        assertThrows(BackingStoreException.class, () -> TextScale.savePercent(() -> readOnly, 150));
    }

    @Test
    public void unsupportedValuesAreNotSaved() throws Exception {
        TextScale.savePercent(() -> prefs, 150);
        assertThrows(IllegalArgumentException.class, () -> TextScale.savePercent(() -> prefs, 175));
        assertEquals(150, TextScale.loadPercent(() -> prefs));
    }

    @Test
    public void nothingChangesAt100() {
        var scale = new TextScale(100);
        assertTrue(scale.stylesheets().isEmpty());
        assertEquals(13, scale.scale(13));
        assertEquals(14.3, scale.scale(14.3));
    }

    @Test
    public void sizesAreScaled() {
        assertEquals(38, new TextScale(125).scale(30));
        assertEquals(45, new TextScale(150).scale(30));
        assertEquals(26.0, new TextScale(200).scale(13.0));
        assertEquals(".root { -fx-font-size: 19.50px; }", new TextScale(150).rootCss(13).trim());
    }

    /** Column widths are stored unscaled */
    @Test
    public void unscaleUndoesScale() {
        for (var percent : TextScale.PRESETS) {
            var scale = new TextScale(percent);
            for (int size = 0; size < 3000; size++) {
                assertEquals(size, scale.unscale(scale.scale(size)), percent + "%");
            }
        }
    }

    @Test
    public void onlyFixedSizesInCssAreScaled() {
        var css = """
                /* .comment { -fx-font-size: 10px; } */
                .a, .b .c {
                  -fx-text-fill: red;
                  -fx-font-size: 14px; /* { */
                }
                .plain { -fx-padding: 5; }
                .points { -fx-font-size:20pt }
                .none { -fx-font-size: 25; -fx-pref-width: 30px; }
                """;
        assertEquals("""
                .a, .b .c { -fx-font-size: 21.00px; }
                .points { -fx-font-size: 30.00pt; }
                .none { -fx-font-size: 37.50px; -fx-pref-width: 45.00px; }
                """, new TextScale(150).scaledCss(css));
    }
}
