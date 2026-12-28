package org.mbari.vars.annotation.ui.swing.annotable;

import org.jdesktop.swingx.decorator.ColorHighlighter;
import org.jdesktop.swingx.table.DefaultTableColumnModelExt;
import org.jdesktop.swingx.table.TableColumnExt;
import org.mbari.vars.annosaurus.sdk.r1.models.Annotation;
import org.mbari.vars.annotation.ui.util.TextScale;
import org.mbari.vars.annotation.util.FormatUtils;

import java.util.Comparator;
import java.util.ResourceBundle;
import java.util.function.Function;


public class AnnotationTableColumnModel extends DefaultTableColumnModelExt {


    public AnnotationTableColumnModel(ResourceBundle i18n, TextScale textScale) {
        super();
        init(i18n, textScale);
    }

    private void init(ResourceBundle i18n, TextScale textScale) {
        addColumn(new AnnotationTableColumn(i18n.getString("annotable.col.timestamp"),
                0,
                safely(Annotation::getRecordedTimestamp),
                90,
                safelyCompare(Annotation::getRecordedTimestamp)));

        addColumn(new AnnotationTableColumn(i18n.getString("annotable.col.elapsedtime"),
                1,
                (a) -> {
                    var et = a.getElapsedTime();
                    if (et != null) {
                        return FormatUtils.formatDuration(et);
                    }
                    else {
                        return null;
                    }
                },
                45,
                safelyCompare(Annotation::getElapsedTime)));

        addColumn(new AnnotationTableColumn(i18n.getString("annotable.col.concept"),
                2,
                Annotation::getConcept,
                140));

        var associationCol = new TableColumnExt(3, 140,  new AssociationListTableCellRenderer(textScale), null);
        var associationId = i18n.getString("annotable.col.association");
        associationCol.setEditable(false);
        associationCol.setIdentifier(associationId);
        associationCol.setHeaderValue(associationId);
        associationCol.setSortable(false);
        associationCol.addHighlighter(new ColorHighlighter(Colors.DEFAULT.getColor(), Colors.DEFAULT_TABLE_TEXT.getColor()));
        addColumn(associationCol);

        var fgsCol = new TableColumnExt(4, 45, new FGSCellRenderer(textScale), null);
        var fgsId = i18n.getString("annotable.col.framegrab");
        fgsCol.setEditable(false);
        fgsCol.setIdentifier(fgsId);
        fgsCol.setHeaderValue(fgsId);
        fgsCol.setSortable(false);
        addColumn(fgsCol);

        addColumn(new AnnotationTableColumn(i18n.getString("annotable.col.observer"),
                5,
                Annotation::getObserver,
                50));

        addColumn(new AnnotationTableColumn(i18n.getString("annotable.col.activity"),
                6,
                Annotation::getActivity,
                50));

        addColumn(new AnnotationTableColumn(i18n.getString("annotable.col.group"),
                7,
                Annotation::getGroup,
                50));

        addColumn(new AnnotationTableColumn(i18n.getString("annotable.col.timecode"),
                8,
                safely(Annotation::getTimecode),
                90,
                safelyCompare(a -> a.getTimecode().toString())));

        addColumn(new AnnotationTableColumn(i18n.getString("annotable.col.duration"),
                9,
                (a) -> {
                    var d = a.getDuration();
                    if (d != null) {
                        return FormatUtils.formatDuration(d);
                    }
                    else {
                        return null;
                    }
                },
                45,
                safelyCompare(Annotation::getDuration)));

    }

    private Function<Annotation, String> safely(Function<Annotation, ?> fn) {
        return (a) -> {
            try {
                var v = fn.apply(a);
                if (v != null) {
                    return v.toString();
                }
                else {
                    return null;
                }
            }
            catch (Exception e) {
                return null;
            }
        };
    }

    // Fix for https://github.com/mbari-media-management/vars-annotation/issues/150
    private Comparator<Annotation> safelyCompare(Function<Annotation, ? extends Comparable> fn) {
        return (o1, o2) -> {
            try {
                var v1 = fn.apply(o1);
                var v2 = fn.apply(o2);
                if (v1 != null && v2 != null) {
                    return v1.compareTo(v2);
                }
                if (v1 == null && v2 == null) {
                    return 0;
                } else if (v1 != null) {
                    return 1;
                }
                return -1;
            }
            catch (Exception e) {
                return 0;
            }
        };
    }

}
