package org.mbari.vars.annotation.ui.swing.annotable;

import org.mbari.vars.annosaurus.sdk.r1.models.Annotation;
import org.mbari.vars.annotation.ui.javafx.Icons;
import org.mbari.vars.annotation.ui.javafx.annotable.FGSValue;
import org.mbari.vars.annotation.ui.swing.JIcons;
import org.mbari.vars.annotation.ui.util.TextScale;

import javax.swing.*;
import javax.swing.table.TableCellRenderer;
import java.awt.*;

public class FGSCellRenderer extends JPanel implements TableCellRenderer {


    // These should match those in annotation.css
    private static final Color defaultColor = Colors.DEFAULT.getColor();
    private static final Color concurrentColor = Colors.CONCURRENT.getColor();
    private static final Color imageColor = Colors.IMAGE.getColor();
    private static final Color jsonColor = Colors.JSON.getColor();
    private static final Color sampleColor = Colors.SAMPLE.getColor();
    private static final Color pendingColor = Colors.ATTENTION.getColor();



    private final int iconSize;
    private final JLabel imageLabel;
    private final JLabel sampleLabel;
    private final JLabel jsonLabel;
    private final JLabel concurrentLabel;
    private final JLabel savedLabel;

    /**
     * @param textScale The icons are scaled along with the text
     */
    public FGSCellRenderer(TextScale textScale) {
        super();
        iconSize = textScale.scale(20);
        imageLabel = buildLabel(Icons.IMAGE, imageColor, "labelImage");
        sampleLabel = buildLabel(Icons.NATURE_PEOPLE, sampleColor, "labelSample");
        jsonLabel = buildLabel(Icons.FORMAT_SHAPES, jsonColor, "labelJson");
        concurrentLabel = buildLabel(Icons.TIMELINE, concurrentColor, "labelConcurrent");
        savedLabel = buildLabel(Icons.CLOUD_UPLOAD, pendingColor, "labelSaved", Icons.CLOUD_DONE);
        initialize();
    }

    private JLabel buildLabel(Icons icon, Color color, String name) {
        return buildLabel(icon, color, name, icon);
    }

    private JLabel buildLabel(Icons icon, Color color, String name, Icons disabledIcon) {
        var label = new JLabel();
        label.setText("");
        label.setHorizontalAlignment(javax.swing.SwingConstants.CENTER);
        var disabledFontIcon = JIcons.asSwing(disabledIcon, iconSize, defaultColor);
        var fontIcon = JIcons.asSwing(icon, iconSize, color);
        label.setDisabledIcon(disabledFontIcon);
        label.setIcon(fontIcon);
        label.setName(name);
        return label;
    }

    /**
     * @param  table Description of the Parameter
     * @param  value Description of the Parameter
     * @param  isSelected Description of the Parameter
     * @param  hasFocus Description of the Parameter
     * @param  row Description of the Parameter
     * @param  column Description of the Parameter
     * @return  The tableCellRendererComponent value
     * @see  javax.swing.table.TableCellRenderer#getTableCellRendererComponent(javax.swing.JTable, java.lang.Object, boolean, boolean, int, int)
     */
    public Component getTableCellRendererComponent(final JTable table, final Object value, final boolean isSelected,
                                                   final boolean hasFocus, final int row, final int column) {
        if (isSelected) {
            setBackground(table.getSelectionBackground());
        }
        else {
            setBackground(table.getBackground());
        }

        final Annotation annotation = (Annotation) value;
        var fgsValue = new FGSValue(annotation);

        imageLabel.setEnabled(fgsValue.hasImage());
        sampleLabel.setEnabled(fgsValue.hasSample());
        concurrentLabel.setEnabled(fgsValue.isConcurrent());
        jsonLabel.setEnabled(fgsValue.hasJson());
        savedLabel.setEnabled(!fgsValue.isSaved());

        return this;
    }


    private void initialize() {
        setLayout(new BoxLayout(this, BoxLayout.LINE_AXIS));
        add(imageLabel);
        add(sampleLabel);
        add(concurrentLabel);
        add(jsonLabel);
        add(savedLabel);
    }
}
