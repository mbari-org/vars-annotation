package org.mbari.vars.annotation.ui.javafx.buttons;

import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.scene.control.*;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.StackPane;
import javafx.scene.text.Text;
import javafx.util.Pair;
import org.mbari.vars.annotation.etc.rxjava.EventBus;
import org.mbari.vars.annotation.ui.UIToolBox;
import org.mbari.vars.annotation.ui.commands.CreateAssociationsCmd;
import org.mbari.vars.annotation.ui.javafx.Icons;
import org.mbari.vars.annosaurus.sdk.r1.models.Annotation;
import org.mbari.vars.annosaurus.sdk.r1.models.Association;
import org.mbari.vars.annotation.etc.jdk.Loggers;
import org.mbari.vars.annotation.ui.javafx.shared.FilteredComboBoxDecorator;
import org.mbari.vars.annotation.ui.messages.ShowExceptionAlert;
import org.mbari.vars.annotation.ui.messages.ShowWarningAlert;
import org.mbari.vars.annotation.ui.util.JFXUtilities;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.ResourceBundle;
import java.util.concurrent.CompletableFuture;

/**
 * Button Controller for adding a sample to an annotation. A sample has
 * 2 associations, one for the sampler, the other for the sample id.
 * <p>
 * A new dialog is built for each use rather than reusing one: closing a window and showing it
 * again is linked to a JavaFX Metal crash on macOS (#208). This class keeps what should outlive
 * a single dialog: the list of samplers (loaded once) and the last sampler picked.
 * @author Brian Schlining
 * @since 2017-09-11T08:57:00
 */
public class SampleBC extends AbstractBC {

    private final Loggers log = new Loggers(getClass());
    /** The sampler concept names. Loaded on first use; loaded again next time if loading failed */
    private CompletableFuture<List<String>> samplers;
    // HACK To track selected sampler after combox is hidden: misbehaving Filter
    private volatile String lastSelectedSampler;


    public SampleBC(Button button, UIToolBox toolBox) {
        super(button, toolBox);
    }

    public void init() {
        ResourceBundle i18n = toolBox.getI18nBundle();
        String tooltip = i18n.getString("buttons.sample");
        Text icon = Icons.ADD_SHOPPING_CART.standardSize();
        initializeButton(tooltip, icon);
    }

    @Override
    protected void apply() {
        JFXUtilities.runOnFXThread(() -> {
            Optional<Pair<String, String>> v = newDialog().showAndWait();
            v.ifPresent(pair -> createAssociation(pair.getKey(), pair.getValue()));
        });
    }


    private Dialog<Pair<String, String>> newDialog() {
        ResourceBundle i18n = toolBox.getI18nBundle();

        ComboBox<String> comboBox = new ComboBox<>();
        comboBox.setEditable(false);
        comboBox.setVisible(false);
        comboBox.getSelectionModel()
                .selectedItemProperty()
                .addListener((obs) -> {
                    String item = comboBox.getSelectionModel().getSelectedItem();
                    log.atDebug().log(() -> "Sampler: " + item);
                    // HACK To track selected sampler after combox is hidden: misbehaving Filter
                    if (item != null) {
                        lastSelectedSampler = item;
                    }
                });

        ProgressIndicator loadingIndicator = new ProgressIndicator();
        loadingIndicator.setMaxSize(24, 24);

        TextField textField = new TextField();
        String by = i18n.getString("buttons.sample.dialog.label.by");
        String id = i18n.getString("buttons.sample.dialog.label.id");
        textField.setPromptText(id);

        // Stack the spinner and combobox in the same cell; spinner shown until data arrives.
        GridPane grid = new GridPane();
        grid.setPadding(new Insets(20, 10, 10, 10));
        grid.setHgap(8);
        grid.setVgap(8);
        grid.add(new Label(by), 0, 0);
        grid.add(new StackPane(loadingIndicator, comboBox), 1, 0);
        grid.add(new Label(id), 0, 1);
        grid.add(textField, 1, 1);

        Dialog<Pair<String, String>> dialog = new Dialog<>();
        dialog.setTitle(i18n.getString("buttons.sample.dialog.title"));
        dialog.setHeaderText(i18n.getString("buttons.sample.dialog.header"));
        dialog.setContentText(i18n.getString("buttons.sample.dialog.content"));
        dialog.setGraphic(Icons.NATURE_PEOPLE.standardSize());
        dialog.setResizable(true);
        dialog.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);
        dialog.getDialogPane().setContent(grid);
        dialog.getDialogPane().getStylesheets().addAll(toolBox.getStylesheets());
        JFXUtilities.focusOnShown(dialog, () -> comboBox);
        dialog.setResultConverter(dialogButton -> {
            if (dialogButton == ButtonType.OK) {
                return new Pair<>(lastSelectedSampler, textField.getText());
            }
            return null;
        });

        // Keep OK disabled until the sampler list has finished loading.
        var okButton = (Button) dialog.getDialogPane().lookupButton(ButtonType.OK);
        okButton.setDisable(true);

        getSamplers().thenAccept(names -> JFXUtilities.runOnFXThread(() -> {
            if (names.isEmpty()) {
                return; // loading failed and the user was warned; keep the spinner and OK disabled
            }
            new FilteredComboBoxDecorator<>(comboBox, FilteredComboBoxDecorator.STARTSWITH_IGNORE_SPACES);
            comboBox.setItems(FXCollections.observableArrayList(names));
            String concept = lastSelectedSampler == null ?
                    toolBox.getAppConfig().getAppAnnotationSampleDefaultConcept() :
                    lastSelectedSampler;
            comboBox.getSelectionModel().select(concept);

            loadingIndicator.setVisible(false);
            comboBox.setVisible(true);
            okButton.setDisable(false);

            // Resize to fit the now-populated combobox if dialog is showing.
            var scene = dialog.getDialogPane().getScene();
            if (scene != null && scene.getWindow() != null && scene.getWindow().isShowing()) {
                scene.getWindow().sizeToScene();
            }
        }));

        return dialog;
    }

    private void createAssociation(String sampleBy, String sampleId) {
        String assNameEquipment = toolBox.getAppConfig()
                .getAppAnnotationSampleAssociationEquipment();
        Association a1 = new Association(assNameEquipment, sampleBy, Association.VALUE_NIL);
        String assNameReference = toolBox.getAppConfig().getAppAnnotationSampleAssociationReference();
        Association a2 = new Association(assNameReference, Association.VALUE_SELF, sampleId);
        EventBus eventBus = toolBox.getEventBus();
        List<Annotation> selectedAnnotations = new ArrayList<>(toolBox.getData().getSelectedAnnotations());
        CreateAssociationsCmd cmd1 = new CreateAssociationsCmd(a1, selectedAnnotations);
        CreateAssociationsCmd cmd2 = new CreateAssociationsCmd(a2, selectedAnnotations);
        eventBus.send(cmd1);
        eventBus.send(cmd2);
    }

    /**
     * The sampler names, loaded once. If the last load failed (empty list) it is tried again.
     * Call on the JavaFX thread.
     */
    private CompletableFuture<List<String>> getSamplers() {
        if (samplers == null || (samplers.isDone() && samplers.join().isEmpty())) {
            samplers = loadSamplers();
        }
        return samplers;
    }

    /** @return the sampler names, or an empty list (after warning the user) if they could not be loaded */
    private CompletableFuture<List<String>> loadSamplers() {
        String defaultSampleConcept = toolBox.getAppConfig().getAppAnnotationSampleDefaultConcept();
        ResourceBundle i18n = toolBox.getI18nBundle();
        String title = i18n.getString("buttons.sample.dialog.title");
        String header = i18n.getString("buttons.sample.dialog.header");
        String content = i18n.getString("buttons.sample.warning.content");

        return toolBox.getServices()
                .conceptService()
                .findPhylogenyDown(defaultSampleConcept)
                .thenApply(opt -> {
                    if (opt.isPresent()) {
                        return opt.get().flatten();
                    }
                    JFXUtilities.runOnFXThread(() ->
                            toolBox.getEventBus().send(new ShowWarningAlert(title, header, content)));
                    return List.<String>of();
                })
                .exceptionally(ex -> {
                    JFXUtilities.runOnFXThread(() ->
                            toolBox.getEventBus().send(new ShowExceptionAlert(title, header, content,
                                    ex instanceof Exception e ? e : new RuntimeException(ex))));
                    return List.of();
                });
    }
}
