package org.mbari.vars.annotation.ui.javafx.shared;

import io.reactivex.rxjava3.core.Observable;
import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.scene.control.*;
import javafx.scene.layout.StackPane;
import org.mbari.vars.annotation.etc.jdk.Loggers;
import org.mbari.vars.annotation.ui.UIToolBox;
import org.mbari.vars.annotation.ui.messages.ReloadServicesMsg;
import org.mbari.vars.annotation.ui.messages.ShowWarningAlert;
import org.mbari.vars.annotation.ui.util.JFXUtilities;
import org.mbari.vars.oni.sdk.r1.models.Concept;

import java.util.List;
import java.util.ResourceBundle;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Creates dialogs for picking a concept from the descendants of a root concept. Each call to
 * {@link #newDialog()} returns a new dialog: closing a window and showing it again is linked to a
 * JavaFX Metal crash on macOS (#208). This controller keeps what should outlive a single dialog:
 * the concept names (loaded once per root concept) and the last concept the user picked.
 *
 * @author Brian Schlining
 * @since 2017-09-19T10:39:00
 */
public class ConceptSelectionDialogController {

    private final UIToolBox toolBox;
    private final Loggers log = new Loggers(getClass());
    private final AtomicLong latestLoad = new AtomicLong();
    private volatile String concept;

    // The fields below are only used on the JavaFX thread
    private boolean loading = false;
    private List<String> concepts = List.of();
    private String rootName;
    private String lastSelection;
    /** The dialog that is showing, so a load that finishes while it is open can fill it */
    private View showing;

    private record View(Dialog<String> dialog, ComboBox<String> comboBox, ProgressIndicator loadingIndicator) {}

    public ConceptSelectionDialogController(UIToolBox toolBox) {
        this.toolBox = toolBox;
        Observable<Object> observable = toolBox.getEventBus().toObserverable();
        observable.ofType(ReloadServicesMsg.class)
                .subscribe(m -> refresh());
    }

    public String getConcept() {
        return concept;
    }

    public void setConcept(String concept, boolean force) {
        boolean doRefresh = force || concept != null && !concept.equals(this.concept);
        this.concept = concept;
        if (doRefresh) {
            refresh();
        }
    }

    /**
     * Creates a new dialog filled with the cached concepts, with the last concept picked selected.
     * Set the title, header, etc. on it, then show it. Call on the JavaFX thread.
     */
    public Dialog<String> newDialog() {
        ComboBox<String> comboBox = new ComboBox<>();
        new FilteredComboBoxDecorator<>(comboBox, FilteredComboBoxDecorator.STARTSWITH_IGNORE_SPACES);
        ProgressIndicator loadingIndicator = new ProgressIndicator();
        loadingIndicator.setMaxSize(24, 24);

        Dialog<String> dialog = new Dialog<>();
        dialog.setResizable(true);
        DialogPane pane = dialog.getDialogPane();
        pane.getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);
        pane.setContent(new StackPane(loadingIndicator, comboBox));
        pane.getStylesheets().addAll(toolBox.getStylesheets());
        JFXUtilities.focusOnShown(dialog, () -> comboBox);
        dialog.setResultConverter(btn -> btn == ButtonType.OK ? comboBox.getValue() : null);

        View view = new View(dialog, comboBox, loadingIndicator);
        fill(view);
        dialog.setOnShowing(e -> showing = view);
        dialog.setOnHidden(e -> {
            String value = comboBox.getValue();
            if (value != null) {
                lastSelection = value;
            }
            if (showing == view) {
                showing = null;
            }
        });
        return dialog;
    }

    /** Shows the spinner while loading, otherwise the concepts. OK is disabled while loading. */
    private void fill(View view) {
        view.comboBox().setVisible(!loading);
        view.loadingIndicator().setVisible(loading);
        var okButton = (Button) view.dialog().getDialogPane().lookupButton(ButtonType.OK);
        if (okButton != null) {
            okButton.setDisable(loading);
        }
        if (!loading) {
            view.comboBox().setItems(FXCollections.observableArrayList(concepts));
            String selection = lastSelection != null && concepts.contains(lastSelection) ? lastSelection : rootName;
            if (selection != null) {
                view.comboBox().getSelectionModel().select(selection);
            }
        }
    }

    private void refresh() {
        String c = concept;
        if (c == null) return;

        // Only the latest load may update the UI; an older one that finishes later is ignored
        long load = latestLoad.incrementAndGet();

        Platform.runLater(() -> {
            loading = true;
            if (showing != null) fill(showing);
        });

        toolBox.getServices()
                .conceptService()
                .findPhylogenyDown(c)
                .whenComplete((opt, ex) -> Platform.runLater(() -> {
                    if (load != latestLoad.get()) {
                        return;
                    }
                    loading = false;
                    List<String> names = ex == null ? opt.map(Concept::flatten).orElse(List.of()) : List.of();
                    if (names.isEmpty()) {
                        // Failed, the root wasn't found, or it has no concepts. Keep whatever was
                        // loaded before so the dialog stays usable, and tell the user.
                        if (ex != null) {
                            log.atWarn().withCause(ex).log("Failed to load the descendants of " + c);
                        }
                        else {
                            log.atWarn().log("No concepts found for " + c);
                        }
                        ResourceBundle i18n = toolBox.getI18nBundle();
                        toolBox.getEventBus().send(new ShowWarningAlert(
                                i18n.getString("conceptselection.warning.title"),
                                i18n.getString("conceptselection.warning.header"),
                                i18n.getString("conceptselection.warning.content") + " " + c));
                    }
                    else {
                        concepts = names;
                        rootName = opt.get().getName();
                        lastSelection = null; // a new root, so start from it
                    }
                    if (showing != null) {
                        fill(showing);
                        var window = showing.dialog().getDialogPane().getScene().getWindow();
                        if (window != null && window.isShowing()) {
                            window.sizeToScene();
                        }
                    }
                }));
    }
}
