package org.mbari.vars.annotation.test.ui.swing.annotable;

import org.junit.jupiter.api.Test;
import org.mbari.vars.annosaurus.sdk.r1.models.Annotation;
import org.mbari.vars.annosaurus.sdk.r1.models.Association;
import org.mbari.vars.annotation.ui.swing.annotable.AssociationListTableCellRenderer;
import org.mbari.vars.annotation.ui.util.TextScale;

import javax.swing.JTable;
import javax.swing.SwingUtilities;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class AssociationListTableCellRendererTest {

    @Test
    public void rowHeightFitsEveryAssociation() {
        var normal = new TextScale(100);
        assertEquals(24, AssociationListTableCellRenderer.rowHeight(0, 17, normal));
        assertEquals(24, AssociationListTableCellRenderer.rowHeight(1, 17, normal));
        assertEquals(68, AssociationListTableCellRenderer.rowHeight(4, 17, normal));

        var large = new TextScale(200);
        assertEquals(48, AssociationListTableCellRenderer.rowHeight(0, 34, large));
        assertEquals(48, AssociationListTableCellRenderer.rowHeight(1, 34, large));
        assertEquals(136, AssociationListTableCellRenderer.rowHeight(4, 34, large));
    }

    /**
     * JList only measures its rows when the prototype value is set, not when its font changes, so
     * the last associations of a row were cut off with larger text.
     */
    @Test
    public void rowsAreTallEnoughForTheScaledFont() throws Exception {
        for (int percent : new int[] {125, 150, 200}) {
            SwingUtilities.invokeAndWait(() -> {
                var scale = new TextScale(percent);
                var table = new JTable(1, 1);
                table.setFont(table.getFont().deriveFont((float) scale.scale(table.getFont().getSize() * 1.1)));
                var annotation = new Annotation();
                annotation.setAssociations(List.of(
                        new Association("a", "self", "1"),
                        new Association("b", "self", "2"),
                        new Association("c", "self", "3")));
                var renderer = new AssociationListTableCellRenderer(scale);
                renderer.getTableCellRendererComponent(table, annotation, false, false, 0, 0);

                var lineHeight = table.getFontMetrics(table.getFont()).getHeight();
                assertTrue(renderer.getFixedCellHeight() >= lineHeight, percent + "%: "
                        + renderer.getFixedCellHeight() + " is less than the font's " + lineHeight);
                assertEquals(renderer.getFixedCellHeight() * 3, table.getRowHeight(0));
            });
        }
    }
}
