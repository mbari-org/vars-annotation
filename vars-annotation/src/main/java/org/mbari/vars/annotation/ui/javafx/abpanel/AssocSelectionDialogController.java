package org.mbari.vars.annotation.ui.javafx.abpanel;

import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import org.mbari.vars.annotation.etc.jdk.Loggers;
import org.mbari.vars.annotation.ui.UIToolBox;
import org.mbari.vars.annotation.ui.messages.ReloadServicesMsg;
import org.mbari.vars.annotation.ui.util.JFXUtilities;
import org.mbari.vars.oni.sdk.r1.models.ConceptAssociationTemplate;
import org.mbari.vars.oni.sdk.r1.models.ConceptDetails;

import java.util.List;
import java.util.Optional;
import java.util.ResourceBundle;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

/**
 * Creates the dialog for defining a new association button. Each call to {@link #showAndWait()}
 * shows a new dialog: closing a window and showing it again is linked to a JavaFX Metal crash
 * on macOS (#208). This controller keeps what should outlive a single dialog: the list of
 * association templates, which is fetched from the server once and again when services reload.
 *
 * @author Brian Schlining
 * @since 2017-10-12T10:36:00
 */
public class AssocSelectionDialogController {

    private final UIToolBox toolBox;
    private final Loggers log = new Loggers(getClass());

    // Only used on the JavaFX thread
    private List<ConceptAssociationTemplate> templates = List.of();
    /** The pane of the dialog that is showing, so templates that arrive while it is open fill it */
    private AssocSelectionPaneController showing;

    public AssocSelectionDialogController(UIToolBox toolBox) {
        this.toolBox = toolBox;
        toolBox.getEventBus()
                .toObserverable()
                .ofType(ReloadServicesMsg.class)
                .subscribe(m -> loadTemplates());
        loadTemplates();
    }

    /**
     * Shows a new dialog and waits for it to close. Call on the JavaFX thread.
     *
     * @return Completes, off the JavaFX thread, with the new association button, or empty if the
     *     user cancelled. The to-concept is mapped to its primary name in the background after the
     *     dialog closes, so the UI doesn't wait on the server.
     */
    public CompletableFuture<Optional<NamedAssociation>> showAndWait() {
        Optional<AssocSelectionPaneController.Selection> selection = newDialog().showAndWait();
        if (selection.isEmpty()) {
            return CompletableFuture.completedFuture(Optional.empty());
        }
        return toNamedAssociation(selection.get()).thenApply(Optional::of);
    }

    /**
     * Maps the picked to-concept to its primary name (falling back to the template's to-concept if
     * none was picked, the lookup fails, or it takes more than 5 seconds).
     */
    private CompletableFuture<NamedAssociation> toNamedAssociation(AssocSelectionPaneController.Selection s) {
        ConceptAssociationTemplate template = s.template();
        CompletableFuture<String> toConcept;
        if (s.toConcept() == null) {
            toConcept = CompletableFuture.completedFuture(template.getToConcept());
        }
        else {
            toConcept = toolBox.getServices()
                    .conceptService()
                    .findDetails(s.toConcept())
                    .copy() // the timeout must not touch a future the service may share
                    .orTimeout(5, TimeUnit.SECONDS)
                    .thenApply(opt -> opt.map(ConceptDetails::getName).orElse(template.getToConcept()))
                    .exceptionally(ex -> {
                        log.atWarn().withCause(ex).log("Failed to look up " + s.toConcept() +
                                "; using " + template.getToConcept());
                        return template.getToConcept();
                    });
        }
        return toConcept.thenApply(name -> new NamedAssociation(
                new ConceptAssociationTemplate(template.getLinkName(), name, s.linkValue()),
                s.nickname()));
    }

    private Dialog<AssocSelectionPaneController.Selection> newDialog() {
        AssocSelectionPaneController pane = AssocSelectionPaneController.newInstance(toolBox);
        pane.setTemplates(templates);

        ResourceBundle i18n = toolBox.getI18nBundle();
        Dialog<AssocSelectionPaneController.Selection> dialog = new Dialog<>();
        dialog.setTitle(i18n.getString("abpane.dialog.title"));
        dialog.setHeaderText(i18n.getString("abpane.dialog.header"));
        dialog.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);
        dialog.getDialogPane().setContent(pane.getRoot());
        dialog.getDialogPane()
                .getStylesheets()
                .addAll(toolBox.getStylesheets());
        dialog.setResultConverter(btnType -> btnType == ButtonType.OK ? pane.getSelection() : null);
        JFXUtilities.focusOnShown(dialog, pane::getSearchTextField);

        // Disable OK until a template is picked and a nickname entered
        Node okButton = dialog.getDialogPane().lookupButton(ButtonType.OK);
        okButton.disableProperty().bind(pane.invalidProperty());

        dialog.setOnShowing(e -> showing = pane);
        dialog.setOnHidden(e -> {
            if (showing == pane) {
                showing = null;
            }
        });
        return dialog;
    }

    private void loadTemplates() {
        toolBox.getServices()
                .conceptService()
                .findAllTemplates()
                .whenComplete((cats, ex) -> Platform.runLater(() -> {
                    if (ex != null) {
                        log.atWarn().withCause(ex).log("Failed to load the association templates");
                        return;
                    }
                    templates = List.copyOf(cats);
                    if (showing != null) {
                        showing.setTemplates(templates);
                    }
                }));
    }
}
