package org.mbari.vars.annotation.ui.javafx.mediadialog;

import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import org.mbari.vars.vampiresquid.sdk.r1.models.Media;
import org.mbari.vars.annosaurus.sdk.r1.AnnotationService;
import org.mbari.vars.vampiresquid.sdk.r1.MediaService;
import org.mbari.vars.annotation.ui.UIToolBox;

import java.util.ResourceBundle;

/**
 * Dialog for selecting VideoReferences (Media) from the {@link MediaService}. Use it once: show
 * it through {@link SelectMediaDialogController}, which creates a new one for each use.
 *
 * @author Brian Schlining
 * @since 2017-06-01T14:11:00
 */
public class SelectMediaDialog extends Dialog<Media> {

//    private final AnnotationService annotationService;
//    private final MediaService mediaService;
    private final ResourceBundle uiBundle;

    private final VideoBrowserPaneController controller;

    public SelectMediaDialog(UIToolBox toolBox,
                             ResourceBundle uiBundle) {
//        this.annotationService = annotationService;
//        this.mediaService = mediaService;
        this.uiBundle = uiBundle;
        controller = new VideoBrowserPaneController(toolBox, uiBundle);
        getDialogPane().setContent(controller.getRoot());
        ButtonType ok = new ButtonType(uiBundle.getString("global.ok"), ButtonBar.ButtonData.OK_DONE);
        ButtonType cancel = new ButtonType(uiBundle.getString("global.cancel"), ButtonBar.ButtonData.CANCEL_CLOSE);
        getDialogPane().getButtonTypes().addAll(ok, cancel);


        setResultConverter(buttonType -> {
            if (buttonType == ok) {
                return controller.getSelectedMedia().orElse(null);
            }
            else {
                return null;
            }
        });
    }

    /**
     * @return What is currently selected in the browser
     */
    public VideoBrowserPaneController.Selection getSelection() {
        return controller.getSelection();
    }

    /**
     * Re-selects a selection saved from an earlier dialog
     */
    public void restoreSelection(VideoBrowserPaneController.Selection selection) {
        controller.restoreSelection(selection);
    }

    /**
     * Releases the browser's event bus subscription. Call after the dialog is closed.
     */
    public void dispose() {
        controller.dispose();
    }



}
