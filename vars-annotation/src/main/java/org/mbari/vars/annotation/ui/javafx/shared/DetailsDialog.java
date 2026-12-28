package org.mbari.vars.annotation.ui.javafx.shared;

import javafx.scene.control.*;
import org.mbari.vars.oni.sdk.r1.models.ConceptAssociationTemplate;
import org.mbari.vars.oni.sdk.r1.models.Details;
import org.mbari.vars.annotation.ui.UIToolBox;
import org.mbari.vars.annotation.ui.util.TextScale;

import java.util.Optional;
import java.util.ResourceBundle;

/**
 * @author Brian Schlining
 * @since 2018-11-30T14:53:00
 */
public class DetailsDialog extends Dialog<Details> {

    private final SearchableDetailEditorPaneController controller;

    public DetailsDialog(UIToolBox toolBox) {


        controller = SearchableDetailEditorPaneController.newInstance(toolBox);

        ResourceBundle i18n = toolBox.getI18nBundle();
        ButtonType ok = new ButtonType(i18n.getString("global.ok"), ButtonBar.ButtonData.OK_DONE);
        ButtonType cancel = new ButtonType(i18n.getString("global.cancel"), ButtonBar.ButtonData.CANCEL_CLOSE);
        DialogPane dialogPane = getDialogPane();
        dialogPane.getButtonTypes().addAll(ok, cancel);
        dialogPane.setContent(controller.getRoot());
        dialogPane.getStylesheets().addAll(toolBox.getStylesheets());
        dialogPane.setPrefWidth(TextScale.current().scale(700));
        Button okButton = (Button) dialogPane.lookupButton(ok);

        // When search textfield is focused disable defautl button or it
        // eats the enter keys strokes preventing search from working
        controller.getSearchTextField()
                .focusedProperty()
                .addListener((obj, oldv, newv) -> okButton.setDefaultButton(!newv));

        setResultConverter(buttonType -> {
            if (buttonType == ok) {
                return controller.getCustomAssociation()
                        .flatMap(a -> Optional.of(new ConceptAssociationTemplate(a.getLinkName(), a.getToConcept(), a.getLinkValue())))
                        .orElse(null);
            }
            else {
                return null;
            }
        });

    }

    public SearchableDetailEditorPaneController getController() {
        return controller;
    }


}
