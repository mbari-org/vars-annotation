package org.mbari.vars.annotation.ui.swing.annotable;

import com.typesafe.config.ConfigFactory;
import org.jdesktop.swingx.JXTable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mbari.vars.annotation.etc.rxjava.EventBus;
import org.mbari.vars.annotation.services.Services;
import org.mbari.vars.annotation.services.VarsServiceFactory;
import org.mbari.vars.annotation.services.oni.PreferencesFactory;
import org.mbari.vars.annotation.ui.Data;
import org.mbari.vars.annotation.ui.UIToolBox;
import org.mbari.vars.annotation.ui.javafx.MemPrefs;
import org.mbari.vars.annotation.ui.util.TextScale;
import org.mbari.vars.oni.sdk.r1.models.User;

import javax.swing.JScrollPane;
import javax.swing.JViewport;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import java.awt.event.InputEvent;
import java.awt.event.MouseEvent;
import java.util.List;
import java.util.ResourceBundle;
import java.util.concurrent.atomic.AtomicReference;
import java.util.prefs.Preferences;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * A user's column widths are stored on the server and shared by all of their computers, but the text
 * size belongs to one computer. So widths are stored as they are at 100%.
 */
public class ColumnWidthPreferencesTest {

    private static final ResourceBundle I18N = ResourceBundle.getBundle("i18n");
    private static final int NARROW = 230;
    /** Wider than all of the columns at 200%, so they get stretched */
    private static final int WIDE = 4000;
    private static final List<Integer> ENLARGED = TextScale.PRESETS.stream().filter(p -> p != 100).toList();

    private final MemPrefs remote = new MemPrefs(null, "", new AtomicReference<>());
    private final String savedColumn = column("annotable.col.timestamp");
    private final String unsavedColumn = column("annotable.col.elapsedtime");

    private interface Action {
        void accept(JXTable table) throws Exception;
    }

    private static String column(String key) {
        return I18N.getString(key);
    }

    @AfterEach
    public void restoreFonts() {
        for (var key : List.of("TableHeader.font", "PopupMenu.font", "Menu.font", "MenuItem.font",
                "CheckBoxMenuItem.font", "RadioButtonMenuItem.font", "ToolTip.font")) {
            UIManager.put(key, null); // Back to the look and feel's own
        }
    }

    private Preferences prefs(String column) {
        return remote.node("brian")
                .node(JXAnnotationTableController.class.getName())
                .node("table-columns")
                .node(column);
    }

    /** Opens the table, signs in, does something with the table and signs out, which saves like closing the app does */
    private void session(int percent, int viewportWidth, Action action) throws Exception {
        PreferencesFactory factory = new PreferencesFactory() {
            @Override public Preferences remoteSystemRoot() { return remote; }
            @Override public Preferences remoteUserRoot(String userName) { return remote.node(userName); }
        };
        // Not Initializer's toolbox. That one logs in to the developer's own servers.
        var services = VarsServiceFactory.noop();
        var toolBox = new UIToolBox(new Data(),
                new Services(services.annotationService(),
                        services.conceptService(),
                        services.imageArchiveService(),
                        services.mediaService(),
                        services.userService(),
                        services.preferencesService(),
                        factory),
                new EventBus(),
                I18N,
                ConfigFactory.load(),
                List.of(),
                null,
                null);
        var controller = new JXAnnotationTableController(toolBox, new TextScale(percent));
        SwingUtilities.invokeAndWait(() -> {
            // No window is needed, as we do the layout ourselves
            var scrollPane = new JScrollPane(controller.getTable());
            scrollPane.setSize(viewportWidth, 200);
            layout(controller.getTable());
            toolBox.getData().setUser(new User("brian", "", "", "", "", "", "brian@mbari.org"));
            layout(controller.getTable());
        });
        action.accept(controller.getTable());
        SwingUtilities.invokeAndWait(() -> toolBox.getData().setUser(null));
    }

    private static void layout(JXTable table) {
        var viewport = (JViewport) table.getParent();
        viewport.getParent().doLayout();
        viewport.doLayout();
        table.doLayout();
    }

    private static int width(JXTable table, String column) {
        return table.getColumn(column).getWidth();
    }

    /** Drags the right border of a column like a user does */
    private static void drag(JXTable table, String column, int dx) throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            var header = table.getTableHeader();
            var rect = header.getHeaderRect(table.getColumnModel().getColumnIndex(column));
            int border = rect.x + rect.width - 1;
            for (int id : new int[] {MouseEvent.MOUSE_MOVED, MouseEvent.MOUSE_PRESSED,
                    MouseEvent.MOUSE_DRAGGED, MouseEvent.MOUSE_RELEASED}) {
                int x = id == MouseEvent.MOUSE_DRAGGED || id == MouseEvent.MOUSE_RELEASED ? border + dx : border;
                header.dispatchEvent(new MouseEvent(header, id, System.currentTimeMillis(),
                        InputEvent.BUTTON1_DOWN_MASK, x, 5, 1, false, MouseEvent.BUTTON1));
                layout(table);
            }
        });
    }

    @Test
    public void savedWidthsAreUnchangedWithoutAResize() throws Exception {
        for (int percent : TextScale.PRESETS) {
            for (int saved : new int[] {77, 101, 133, 250}) {
                prefs(savedColumn).putInt("width", saved);
                for (int i = 0; i < 3; i++) {
                    session(percent, NARROW, table ->
                            assertEquals(new TextScale(percent).scale(saved), width(table, savedColumn), percent + "%"));
                    assertEquals(saved, prefs(savedColumn).getInt("width", -1), percent + "%");
                }
            }
        }
    }

    @Test
    public void openingAndClosingSavesNothingWhenEnlarged() throws Exception {
        for (int percent : ENLARGED) {
            for (int viewportWidth : new int[] {NARROW, WIDE}) {
                prefs(savedColumn).putInt("width", 133);
                session(percent, viewportWidth, table -> {
                    if (viewportWidth == WIDE) {
                        assertTrue(width(table, savedColumn) > new TextScale(percent).scale(133), "not stretched");
                    }
                });
                assertEquals(133, prefs(savedColumn).getInt("width", -1), percent + "%");
                assertNull(prefs(savedColumn).get("visible", null));
                assertNull(prefs(unsavedColumn).get("width", null), percent + "%");
                assertNull(prefs(unsavedColumn).get("visible", null));
            }
        }
    }

    /** This is how it worked before there was a text size */
    @Test
    public void everyActualWidthIsSavedAt100() throws Exception {
        for (int viewportWidth : new int[] {NARROW, WIDE}) {
            var actual = new AtomicReference<Integer>();
            session(100, viewportWidth, table -> actual.set(width(table, unsavedColumn)));
            assertEquals(actual.get(), prefs(unsavedColumn).getInt("width", -1));
            assertEquals("true", prefs(unsavedColumn).get("visible", null));
        }
    }

    @Test
    public void resizedColumnsAreSavedUnscaled() throws Exception {
        for (int percent : TextScale.PRESETS) {
            var scale = new TextScale(percent);
            for (var column : List.of(savedColumn, unsavedColumn)) {
                prefs(savedColumn).putInt("width", 133);
                prefs(unsavedColumn).remove("width");
                var other = column.equals(savedColumn) ? unsavedColumn : savedColumn;
                var resized = new AtomicReference<Integer>();
                session(percent, NARROW, table -> {
                    int before = width(table, column);
                    drag(table, column, 41);
                    assertEquals(before + 41, width(table, column), percent + "%");
                    resized.set(width(table, column));
                });
                int stored = prefs(column).getInt("width", -1);
                assertEquals(scale.unscale(resized.get()), stored, percent + "%");
                if (percent != 100) {
                    assertEquals(other.equals(savedColumn) ? 133 : -1, prefs(other).getInt("width", -1), percent + "%");
                }

                session(percent, NARROW, table ->
                        assertEquals(resized.get(), width(table, column), 1, percent + "%"));
                assertEquals(stored, prefs(column).getInt("width", -1), percent + "%");
            }
        }
    }

    /** Resizing a stretched column affects them all. The table should look like the user left it when it's opened again. */
    @Test
    public void resizingAStretchedColumnIsSaved() throws Exception {
        for (int percent : ENLARGED) {
            prefs(savedColumn).putInt("width", 133);
            prefs(unsavedColumn).remove("width");
            var resized = new AtomicReference<List<Integer>>();
            session(percent, WIDE, table -> {
                int before = width(table, savedColumn);
                drag(table, savedColumn, 41);
                assertEquals(before + 41, width(table, savedColumn), 2, percent + "%");
                resized.set(List.of(width(table, savedColumn), width(table, unsavedColumn)));
            });
            int stored = prefs(savedColumn).getInt("width", -1);
            assertTrue(stored > 133, percent + "%: " + stored);

            session(percent, WIDE, table -> {
                assertEquals(resized.get().get(0), width(table, savedColumn), 3, percent + "%");
                assertEquals(resized.get().get(1), width(table, unsavedColumn), 3, percent + "%");
            });
            assertEquals(stored, prefs(savedColumn).getInt("width", -1), percent + "%");
        }
    }

    @Test
    public void hidingAColumnIsSaved() throws Exception {
        for (int percent : TextScale.PRESETS) {
            prefs(unsavedColumn).remove("visible");
            session(percent, NARROW, table -> SwingUtilities.invokeAndWait(() ->
                    table.getColumnExt(unsavedColumn).setVisible(false)));
            assertEquals("false", prefs(unsavedColumn).get("visible", null), percent + "%");
        }
    }
}
