package org.mbari.vars.annotation.ui.javafx.abpanel;

import javafx.beans.binding.Bindings;
import javafx.beans.binding.BooleanBinding;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.control.ComboBox;
import javafx.scene.control.TextField;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.GridPane;
import org.mbari.vars.annotation.etc.jdk.ListUtils;
import org.mbari.vars.annotation.ui.Initializer;
import org.mbari.vars.annotation.ui.UIToolBox;
import org.mbari.vars.annotation.ui.javafx.shared.FilteredComboBoxDecorator;
import org.mbari.vars.annotation.ui.javafx.shared.HierarchicalConceptComboBoxDecorator;
import org.mbari.vars.annotation.ui.util.TextScale;
import org.mbari.vars.oni.sdk.r1.models.ConceptAssociationTemplate;

import java.util.List;
import java.util.Optional;

/**
 * Controller for AssociationSelectionPane.fxml, the content of the dialog that defines a new
 * association button. Create a new one for each dialog with {@link #newInstance(UIToolBox)};
 * {@link AssocSelectionDialogController} builds the dialog around it.
 */
public class AssocSelectionPaneController {

    private UIToolBox toolBox;

    @FXML
    private GridPane root;

    @FXML
    private ComboBox<String> toConceptComboBox;

    @FXML
    private TextField linkValueTextField;

    @FXML
    private TextField searchTextField;

    @FXML
    private ComboBox<ConceptAssociationTemplate> assocComboBox;

    @FXML
    private TextField nicknameTextField;

    /**
     * What the user entered. toConcept is what they picked in the to-concept box (may be null or a
     * name that still needs mapping to its primary name).
     */
    public record Selection(ConceptAssociationTemplate template, String toConcept, String linkValue, String nickname) {}

    @FXML
    void initialize() {
        toolBox = Initializer.getToolBox();

        // Trigger search when enter is pressed in search field
        searchTextField.setOnKeyPressed(event -> {
            if (event.getCode() == KeyCode.ENTER) {
                searchTemplates(searchTextField.getText());
            }
        });

        var decorator = new HierarchicalConceptComboBoxDecorator(toConceptComboBox, toolBox);
        new FilteredComboBoxDecorator<>(toConceptComboBox, FilteredComboBoxDecorator.STARTSWITH_IGNORE_SPACES);

        assocComboBox.getSelectionModel()
                .selectedItemProperty()
                .addListener((obs, oldv, newv) -> {
                    if (newv == null) {
                        toConceptComboBox.setItems(FXCollections.observableArrayList());
                        linkValueTextField.setText(null);
                    }
                    else {
                        decorator.setConcept(newv.getToConcept());
                        linkValueTextField.setText(newv.getLinkValue());
                    }
                });
    }

    public static AssocSelectionPaneController newInstance(UIToolBox toolBox) {
        FXMLLoader loader = new FXMLLoader(AssocSelectionPaneController.class
                .getResource("/fxml/AssociationSelectionPane.fxml"), toolBox.getI18nBundle());
        try {
            TextScale.current().scaleFixedSizes(loader.load());
            return loader.getController();
        }
        catch (Exception e) {
            throw new RuntimeException("Failed to load AssociationSelectionPane from FXML", e);
        }
    }

    public GridPane getRoot() {
        return root;
    }

    public TextField getSearchTextField() {
        return searchTextField;
    }

    public void setTemplates(List<ConceptAssociationTemplate> templates) {
        assocComboBox.setItems(FXCollections.observableArrayList(templates));
    }

    /**
     * @return true while the input can't make an association: no template picked or no nickname
     */
    public BooleanBinding invalidProperty() {
        return Bindings.createBooleanBinding(
                () -> assocComboBox.getSelectionModel().isEmpty() ||
                        Optional.ofNullable(nicknameTextField.getText())
                                .map(s -> s.trim().isEmpty())
                                .orElse(true),
                assocComboBox.getSelectionModel().selectedItemProperty(),
                nicknameTextField.textProperty());
    }

    /**
     * @return What the user entered, or null if the input is incomplete
     */
    public Selection getSelection() {
        ConceptAssociationTemplate item = assocComboBox.getSelectionModel().getSelectedItem();
        String name = nicknameTextField.getText();
        if (item == null || name == null || name.isEmpty()) {
            return null;
        }
        return new Selection(item,
                toConceptComboBox.getSelectionModel().getSelectedItem(),
                linkValueTextField.getText(),
                name);
    }

    private void searchTemplates(String search) {
        List<ConceptAssociationTemplate> templates = assocComboBox.getItems();
        int startIdx = assocComboBox.getSelectionModel().getSelectedIndex() + 1;
        ListUtils.search(search, templates, startIdx, ConceptAssociationTemplate::toString)
                .ifPresent(cat -> assocComboBox.getSelectionModel().select(cat));
    }
}
