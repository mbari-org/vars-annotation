package org.mbari.vars.annotation.ui.swing.annotable;

import org.mbari.vars.annosaurus.sdk.r1.models.Annotation;
import org.mbari.vars.annotation.ui.util.TextScale;

import javax.swing.table.AbstractTableModel;
import javax.swing.table.TableColumnModel;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.ResourceBundle;

public class AnnotationTableModel extends AbstractTableModel {

    private final TableColumnModel tableColumnModel;
    private final List<Annotation> annotations = new ArrayList<>();

    public AnnotationTableModel(ResourceBundle i18n) {
        this(i18n, TextScale.current());
    }

    AnnotationTableModel(ResourceBundle i18n, TextScale textScale) {
        this.tableColumnModel = new AnnotationTableColumnModel(i18n, textScale);
    }

    public void addAnnotation(Annotation a) {
        annotations.add(a);
        int i = annotations.size() - 1;
        fireTableRowsInserted(i, i);
    }

    public void updateAnnotation(Annotation a) {
        int i = annotations.indexOf(a);
        // Not every updated annotation is in this table. Firing an event with an invalid
        // row index corrupts the state of the table's RowSorter, which breaks sorting.
        if (i > -1) {
            annotations.set(i, a);
            fireTableRowsUpdated(i, i);
        }
    }

    public void removeAnnotation(Annotation a) {
        int i = annotations.indexOf(a);
        removeAnnotationAt(i);
//        if (i > -1) {
//            annotations.remove(i);
//        }
//        fireTableRowsDeleted(i, i);
    }

    public void removeAnnotationAt(int idx) {
        if (idx > -1 && idx < annotations.size()) {
            annotations.remove(idx);
            fireTableRowsDeleted(idx, idx);
        }
    }

    public void addAnnotations(Collection<Annotation> xs) {
        if (xs != null && !xs.isEmpty()) {
            int i = annotations.size();
            int j = xs.size() + i - 1;
            annotations.addAll(xs);
            fireTableRowsInserted(i, j);
        }
    }


    public void clear() {
        int n = annotations.size() - 1;
        annotations.clear();
        if (n > -1) {
            fireTableRowsDeleted(0, n);
        }
    }

    @Override
    public int getRowCount() {
        return annotations.size();
    }

    @Override
    public int getColumnCount() {
        return tableColumnModel.getColumnCount();
    }

    @Override
    public Object getValueAt(int rowIndex, int columnIndex) {
        return getAnnotationAt(rowIndex);
    }

    public Annotation getAnnotationAt(int rowIndex) {
        if (rowIndex < annotations.size() && rowIndex > -1) {
            return annotations.get(rowIndex);
        }
        else {
            return null;
        }
    }

    public int getAnnotationRow(Annotation a) {
        return annotations.indexOf(a);
    }

    public TableColumnModel getTableColumnModel() {
        return tableColumnModel;
    }
}
