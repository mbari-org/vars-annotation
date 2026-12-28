package org.mbari.vars.annotation.ui.javafx.annotable;

import javafx.application.Platform;
import javafx.beans.property.BooleanProperty;
import javafx.collections.FXCollections;
import javafx.scene.control.ListView;
import javafx.scene.control.TableCell;
import org.mbari.vars.annosaurus.sdk.r1.models.Annotation;
import org.mbari.vars.annosaurus.sdk.r1.models.Association;
import org.mbari.vars.annotation.ui.Initializer;
import org.mbari.vars.annotation.ui.util.TextScale;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/**
 * @author Brian Schlining
 * @since 2017-05-22T16:20:00
 */
public class AssociationsTableCell extends TableCell<Annotation, List<Association>> {

    private final ListView<Association> listView = new ListView<>();
    private static final Comparator<Association> alphabetical = Association.ALPHABETICAL_COMPARATOR;

    private final BooleanProperty showJsonAssociations;

    public AssociationsTableCell() {
        getStyleClass().add("annotable-association-cell");
        listView.setEditable(false);
        // Disable selection
        listView.getSelectionModel()
                .selectedIndexProperty()
                .addListener((obs, oldv, newv) ->
                        Platform.runLater(() -> listView.getSelectionModel().clearSelection()));

        // Bleck!! FIXME use toolbox in constructor. This is hacky spaghetti code.
        showJsonAssociations = Initializer.getToolBox().getData().showJsonAssociationsProperty();

    }

    public ListView<Association> getListView() {
        return listView;
    }

    @Override
    protected void updateItem(List<Association> item, boolean empty) {

        super.updateItem(item, empty);
        if (item  == null || empty) {
            setText(null);
            listView.setItems(FXCollections.emptyObservableList());
            listView.setPrefSize(listView.getWidth(), 0);
            setGraphic(null);
        }
        else {
            setText(null);
            var filteredItems = item.stream()
                    .filter(a -> showJsonAssociations.get() || !"application/json".equalsIgnoreCase(a.getMimeType()))
                    .toList();
            var sortedItems = FXCollections.observableArrayList(filteredItems);
            sortedItems.sort(alphabetical);
            listView.setItems(sortedItems);
            listView.setPrefSize(listView.getWidth(), filteredItems.size() * TextScale.current().scale(26));
            setGraphic(listView);
        }
    }
}
