package org.mbari.vars.annotation.ui.util;

import org.junit.jupiter.api.Test;
import org.mbari.vars.annotation.ui.javafx.MemPrefs;

import java.util.concurrent.atomic.AtomicReference;
import java.util.prefs.BackingStoreException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

public class UiZoomTest {

    private final MemPrefs prefs = new MemPrefs(null, "", new AtomicReference<>());

    @Test
    public void defaultsTo100() {
        assertEquals(100, UiZoom.loadPercent(() -> prefs));
    }

    @Test
    public void savedPresetsAreReadBack() throws Exception {
        for (var percent : UiZoom.PRESETS) {
            UiZoom.savePercent(() -> prefs, percent);
            assertEquals(percent, UiZoom.loadPercent(() -> prefs));
        }
    }

    @Test
    public void unusableStoredValuesFallBackTo100() {
        for (var value : new String[] {"", "abc", "1.5", "0", "-150", "50", "99", "201", "99999999999"}) {
            prefs.put(UiZoom.PREF_KEY, value);
            assertEquals(100, UiZoom.loadPercent(() -> prefs), "stored value '" + value + "'");
        }
    }

    @Test
    public void preferencesThatCannotBeOpenedFallBackTo100() {
        assertEquals(100, UiZoom.loadPercent(() -> {
            throw new SecurityException("Could not open the preferences");
        }));
    }

    @Test
    public void unsupportedAndFailedSavesAreReported() {
        var readOnly = new MemPrefs(null, "", new AtomicReference<>()) {
            @Override
            public void flush() throws BackingStoreException {
                throw new BackingStoreException("read only");
            }
        };
        assertThrows(BackingStoreException.class, () -> UiZoom.savePercent(() -> readOnly, 150));
        assertThrows(IllegalArgumentException.class, () -> UiZoom.savePercent(() -> prefs, 115));
    }

    @Test
    public void renderScaleIsLimitedButNeverBelowTheMonitors() {
        assertEquals(1, UiZoom.renderScale(1, 0.75));
        assertEquals(1.5, UiZoom.renderScale(1, 1.5));
        assertEquals(2, UiZoom.renderScale(1, 2));
        assertEquals(3, UiZoom.renderScale(2, 2));
        assertEquals(3.5, UiZoom.renderScale(3.5, 2));
    }
}
