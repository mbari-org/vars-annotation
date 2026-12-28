package org.mbari.vars.annotation.ui.swing.annotable;

import org.mbari.vars.annotation.etc.swing.ListListModel;
import org.mbari.vars.annotation.etc.swing.table.ListTableCellRenderer;
import org.mbari.vars.annotation.ui.util.TextScale;
import org.mbari.vars.annosaurus.sdk.r1.models.Annotation;
import org.mbari.vars.annosaurus.sdk.r1.models.Association;

import javax.swing.*;
import java.awt.*;
import java.util.ArrayList;

public class AssociationListTableCellRenderer extends ListTableCellRenderer {

    private static final String PROTOTYPE = "0123456789012345678901234567890";
    private static final int MIN_ROW_HEIGHT = 24;

    private final TextScale textScale;
    private Font measuredFont;

    public AssociationListTableCellRenderer() {
        this(TextScale.current());
    }

    public AssociationListTableCellRenderer(TextScale textScale) {
        super();
        this.textScale = textScale;
        setPrototypeCellValue(PROTOTYPE); // required for resize to work
        var cellRenderer = new AssociationListCellRenderer();
        cellRenderer.setOpaque(false);
        cellRenderer.setForeground(Colors.DEFAULT_TABLE_TEXT.getColor());
        cellRenderer.setBackground(Colors.DEFAULT.getColor());
        setCellRenderer(cellRenderer);
        setForeground(Colors.DEFAULT_TABLE_TEXT.getColor());
        setBackground(Colors.DEFAULT.getColor());
        ToolTipManager.sharedInstance().registerComponent(this);
    }


    @Override
    public Component getTableCellRendererComponent(JTable table, Object value, boolean isSelected, boolean hasFocus, int row, int column) {
        final var component = super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, column);
        measureCells();
        final int cellHeight = rowHeight(getModel().getSize(), getFixedCellHeight(), textScale);
        final Dimension preferredSize = component.getPreferredSize();
        if (cellHeight != table.getRowHeight(row)) {
            preferredSize.setSize(preferredSize.getWidth(), cellHeight);
            component.setPreferredSize(preferredSize);
            table.setRowHeight(row, cellHeight);
        }
        return component;
    }

    /**
     * A JList measures its prototype value when that is set, but not again when its font changes. The
     * table's scaled font is much larger than the one used in the constructor, so without this the
     * rows would be too short for all of their associations.
     */
    private void measureCells() {
        if (!textScale.isDefault() && !getFont().equals(measuredFont)) {
            measuredFont = getFont();
            setPrototypeCellValue(null); // setting an equal value again is ignored
            setPrototypeCellValue(PROTOTYPE);
        }
    }

    /**
     * @param numAssociations The number of associations in the row
     * @param associationHeight The height of one association in pixels
     * @return The height of a table row that shows all of its associations
     */
    public static int rowHeight(int numAssociations, int associationHeight, TextScale textScale) {
        return Math.max(textScale.scale(MIN_ROW_HEIGHT), associationHeight * Math.max(1, numAssociations));
    }

    /**
     * Sets the string for the cell being rendered to <code>value</code>.
     * Overrides the super class to avoid Problems with shared renderers.
     *
     * @param  value the <code>List</code> for this cell; if value is <code>null</code> it sets the value to an empty string
     * @see  JLabel#setText
     */
    @Override
    protected void setValue(final Object value) {
        // Sort them in the view
        final Annotation annotation = (Annotation) value;
        if (annotation != null) {
            var associations = new ArrayList<>(annotation.getAssociations());
            associations.sort(Association.ALPHABETICAL_COMPARATOR);
            final ListModel<Association> listModel = (ListModel<Association>) new ListListModel(associations);
            setModel(listModel);
        }
        else {
            setModel(null);
        }
    }
}
