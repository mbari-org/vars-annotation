package org.mbari.vars.annotation.ui.javafx.mediadialog;

import javafx.stage.Window;
import org.mbari.vars.annotation.ui.UIToolBox;
import org.mbari.vars.vampiresquid.sdk.r1.models.Media;

import java.util.Optional;

/**
 * Shows a new {@link SelectMediaDialog} each time instead of reusing one. Closing a window and
 * showing it again is linked to a JavaFX Metal crash on macOS (#208). The one thing worth
 * keeping between uses, where the user was in the browser, is saved here and restored in the
 * next dialog.
 */
public class SelectMediaDialogController {

    private final UIToolBox toolBox;
    private VideoBrowserPaneController.Selection lastSelection;

    public SelectMediaDialogController(UIToolBox toolBox) {
        this.toolBox = toolBox;
    }

    /**
     * Shows a new dialog and waits for it to close. Call on the JavaFX thread.
     *
     * @param owner The window that owns the dialog. Can be null.
     * @return The media the user picked, or empty if they cancelled
     */
    public Optional<Media> showAndWait(Window owner) {
        SelectMediaDialog dialog = new SelectMediaDialog(toolBox, toolBox.getI18nBundle());
        dialog.getDialogPane()
                .getStylesheets()
                .addAll(toolBox.getStylesheets());
        if (owner != null) {
            dialog.initOwner(owner);
        }
        dialog.restoreSelection(lastSelection);
        try {
            return dialog.showAndWait();
        }
        finally {
            lastSelection = dialog.getSelection();
            dialog.dispose();
        }
    }
}
