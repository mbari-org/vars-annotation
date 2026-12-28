package org.mbari.vars.annotation.ui.javafx;


import javafx.application.Platform;
import javafx.scene.control.Button;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Skin;
import javafx.scene.control.SplitPane;
import javafx.scene.control.skin.ScrollPaneSkin;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.scene.text.Text;
import org.mbari.vars.annotation.ui.UIToolBox;
import org.mbari.vars.annotation.ui.events.AnnotationsSelectedEvent;
import org.mbari.vars.annotation.ui.events.MediaControlsChangedEvent;
import org.mbari.vars.annotation.ui.mediaplayers.MediaControls;
import org.mbari.vars.annosaurus.sdk.r1.models.Annotation;
import org.mbari.vars.annotation.ui.services.CachedReferenceNumberDecorator;
import org.mbari.vars.annotation.ui.javafx.abpanel.AssocButtonPanesController;
import org.mbari.vars.annotation.ui.javafx.buttons.*;
import org.mbari.vars.annotation.ui.javafx.roweditor.RowEditorController;
import org.mbari.vars.annotation.ui.util.TextScale;

import java.util.Collection;
import java.util.prefs.Preferences;

/**
 * @author Brian Schlining
 * @since 2017-09-14T11:28:00
 */
public class ControlsPaneController {

    private SplitPane root;
    private final Pane emptyControlsPane;
    private RowEditorController rowEditorController;
    private AssocButtonPanesController assocBtnPane;
    private final UIToolBox toolBox;
    private FlowPane buttonPane;
    private VBox rightPane;
    private static final String splitPaneKey = "split-pane";

    public ControlsPaneController(UIToolBox toolBox) {
        this.toolBox = toolBox;

        toolBox.getEventBus()
                .toObserverable()
                .ofType(MediaControlsChangedEvent.class)
                .subscribe(e -> updateMediaControlPane(e.get()));

        emptyControlsPane = new Pane();
        var width = TextScale.current().scale(440);
        var height = TextScale.current().scale(80);
        emptyControlsPane.setPrefSize(width, height);
        emptyControlsPane.setMaxSize(width, height);
        emptyControlsPane.setMinSize(width, height);

        Runtime.getRuntime()
                .addShutdownHook(new Thread(() -> saveDividerPositions(splitPaneKey, getRoot())));
    }

    private void updateMediaControlPane(MediaControls<?, ?> mediaControls) {
        Platform.runLater(() -> {
            Pane pane = emptyControlsPane;
            if (mediaControls != null && mediaControls.getMediaControlPanel() != null) {
                pane = mediaControls.getMediaControlPanel();
            }

            getRightPane().getChildren().removeFirst();
            getRightPane().getChildren().addFirst(pane);
        });
    }

    public SplitPane getRoot() {
        if (root == null) {
            if (getAssocBtnPane() == null) {
                root = new SplitPane(getRowEditorController().getRoot(), getRightPane());
            }
            else {
                root = new SplitPane(getRowEditorController().getRoot(),
                        getRightPane(),
                        getAssocBtnPane().getRoot());
            }
            loadDividerPositions(splitPaneKey, root);
        }
        return root;
    }



    public FlowPane getButtonPane() {
        if (buttonPane == null) {
            buttonPane = new FlowPane();
            // The wrap length sets the minimum height, which takes space from the concept buttons below. With larger
            // icons use the width of the usual media controls above it, as it needs fewer rows. It scrolls if it needs more.
            if (!TextScale.current().isDefault()) {
                buttonPane.setPrefWrapLength(TextScale.current().scale(440D));
            }

            Button deleteBtn = new Button();
            new DeleteSelectedAnnotationsBC(deleteBtn, toolBox);

            Button newBtn = new Button();
            new NewAnnotationBC(newBtn, toolBox);

            Button dupBtn = new Button();
            new DuplicateAnnotationBC(dupBtn, toolBox);

            Button copyBtn = new Button();
            new CopyAnnotationBC(copyBtn, toolBox);

            Button framegrabBtn = new Button();
            new FramecaptureBC(framegrabBtn, toolBox);

            Button copyFramegrabBtn = new Button();
            new CopyAnnotationWithFramecaptureBC(copyFramegrabBtn, toolBox);

            Button detachBtn = new Button();
            new DetachFramegrabsBC(detachBtn, toolBox);

            Button sampleBtn = new Button();
            new SampleBC(sampleBtn, toolBox);

            Button commentBtn = new Button();
            new CommentBC(commentBtn, toolBox);

            CachedReferenceNumberDecorator decorator = new CachedReferenceNumberDecorator(toolBox);

            Button newRefBtn = new Button();
            new NewReferenceNumberBC(newRefBtn, toolBox, decorator);

            Button oldRefBtn = new Button();
            new OldReferenceNumberBC(oldRefBtn, toolBox, decorator);

            Button uponBtn = new Button();
            new UponBC(uponBtn, toolBox);

            Button pqBtn = new Button();
            new PopulationQuantityBC(pqBtn, toolBox);

            Button durationBtn = new Button();
            new SetDurationBC(durationBtn, toolBox);

            Button deleteDurationBtn = new Button();
            new DeleteDurationBC(deleteDurationBtn, toolBox);

            Button mlBtn = new Button();
            new MachineLearningBC(mlBtn, toolBox);

            Button localizationBtn = new Button();
            new AddLocalizationBC(localizationBtn, toolBox);

//            Button denseBtn = new JFXButton();
//            new TempDenseBC(denseBtn, toolBox);
//
//            Button ninesBtn = new JFXButton();
//            new TempPopulationNinesBC(ninesBtn, toolBox);

            buttonPane.getChildren().addAll(newBtn, dupBtn, copyBtn, framegrabBtn, copyFramegrabBtn,
                    detachBtn, mlBtn, localizationBtn, sampleBtn, newRefBtn, oldRefBtn, uponBtn, pqBtn,
                    commentBtn, durationBtn, deleteDurationBtn, deleteBtn);

        }
        return buttonPane;
    }

    public RowEditorController getRowEditorController() {
        if (rowEditorController == null) {
            rowEditorController = new RowEditorController();
            rowEditorController.getRoot().setPrefSize(700, 300);
            toolBox.getEventBus()
                    .toObserverable()
                    .ofType(AnnotationsSelectedEvent.class)
                    .subscribe(e -> {
                        Collection<Annotation> annotations = e.get();
                        if (annotations.size() == 1) {
                            rowEditorController.setAnnotation(annotations.iterator().next());
                        }
                        else {
                            rowEditorController.setAnnotation(null);
                        }
                    });
        }
        return rowEditorController;
    }

    private AssocButtonPanesController getAssocBtnPane() {
        if (assocBtnPane == null) {
            assocBtnPane = new AssocButtonPanesController(toolBox);
        }
        return assocBtnPane;
    }

    private VBox getRightPane() {
        if (rightPane == null) {
            rightPane = new VBox(emptyControlsPane, scrollable(getButtonPane()));
        }
        return rightPane;
    }

    /**
     * In a narrow or low pane the buttons wrap into more rows than fit, so let them scroll. When they do fit
     * this looks, and is sized, like the buttons on their own.
     */
    static ScrollPane scrollable(FlowPane buttons) {
        var scrollPane = new ScrollPane(buttons) {
            @Override
            protected Skin<?> createDefaultSkin() {
                var skin = new ScrollPaneSkin(this);
                // The skin keeps an image of the content in graphics memory. When that runs low, JavaFX drops
                // the image of the annotation table and draws the table blank until Swing repaints it.
                lookup(".viewport").setCache(false);
                return skin;
            }

            @Override
            protected double computeMinWidth(double height) {
                return buttons.minWidth(height);
            }

            @Override
            protected double computeMinHeight(double width) {
                return buttons.minHeight(width);
            }
        };
        scrollPane.setFitToWidth(true);
        scrollPane.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        scrollPane.setStyle("-fx-background-color: transparent; -fx-background-insets: 0; -fx-padding: 0; -fx-border-width: 0;");
        VBox.setVgrow(scrollPane, Priority.ALWAYS); // Only scroll if there really is no more room
        return scrollPane;
    }

    private void saveDividerPositions(String name, SplitPane pane) {
        // Pref path is UserNode/Class/name/0 (or 1 or 2)
        Preferences p0 = Preferences.userNodeForPackage(getClass());
        Preferences p1 = p0.node(name);
        double[] pos = pane.getDividerPositions();
        for (int i = 0; i < pos.length; i++) {
            p1.putDouble(i+ "", pos[i]);
        }
    }

    private void loadDividerPositions(String name, SplitPane pane) {
        Preferences p0 = Preferences.userNodeForPackage(getClass());
        Preferences p1 = p0.node(name);
        double[] positions = pane.getDividerPositions();
        for (int i = 0; i < positions.length; i++) {
            try {
                double v = p1.getDouble(i + "", positions[i]);
                pane.setDividerPosition(i, v);
            }
            catch (Exception e) {
                // TODO log it
            }
        }
    }

    static class AddAssociationBC extends AbstractBC {

        public AddAssociationBC(Button button, UIToolBox toolBox) {
            super(button, toolBox);
        }

        @Override
        protected void apply() {

        }

        @Override
        protected void init() {
            String tooltip = toolBox.getI18nBundle().getString("buttons.association");
            Text icon = Icons.CREATE.standardSize();
            initializeButton(tooltip, icon);

            // TODO show dialog for adding and annotation to the pane
        }
    }




}
