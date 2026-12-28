package org.mbari.vars.annotation.ui.javafx;

import javafx.application.Platform;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.scene.control.*;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.BorderPane;
import javafx.scene.text.Text;
import javafx.stage.Window;
import javafx.util.StringConverter;
import org.mbari.vars.annosaurus.sdk.r1.models.Annotation;
import org.mbari.vars.annosaurus.sdk.r1.models.ImageReference;
import org.mbari.vars.annotation.ui.UIToolBox;
import org.mbari.vars.annotation.ui.javafx.imagestage.ImageStage2;
import org.mbari.vars.annotation.ui.messages.SaveImageMsg;

import java.util.List;

public class ImageViewController {


    private final UIToolBox toolBox;
    private final ObjectProperty<Annotation> annotation = new SimpleObjectProperty<>();
    private ImageView imageView;
    private BorderPane root;
    private ComboBox<ImageReference> comboBox;
    // TODO pull image stage into separate controller and add image annotation functions
    /**
     * The pop-out window, or null when it is closed. A new one is created each time it is opened
     * rather than reusing one: closing a window and showing it again is linked to a JavaFX Metal
     * crash on macOS (#208).
     */
    private ImageStage2 imageStage;
    /** Size and position of the last pop-out window, so the next one opens the same way */
    private Double lastX, lastY, lastWidth, lastHeight;

    public ImageViewController(UIToolBox toolBox) {
        this.toolBox = toolBox;
    }

    private ImageStage2 newImageStage() {
        ImageStage2 stage = new ImageStage2();
        stage.getScene()
                .getStylesheets()
                .addAll(toolBox.getStylesheets());
        stage.getScene()
                .setOnKeyPressed(keyEvent -> {
                    if (keyEvent.isMetaDown()) {
                        switch (keyEvent.getCode()) {
                            case S: saveImage(stage); break;
                            case W: stage.close();
                        }
                    }
                });
        stage.getRoot().setTop(newToolBar(stage));

        if (lastWidth != null) {
            stage.setX(lastX);
            stage.setY(lastY);
            stage.setWidth(lastWidth);
            stage.setHeight(lastHeight);
        }
        stage.setOnHidden(evt -> {
            lastX = stage.getX();
            lastY = stage.getY();
            lastWidth = stage.getWidth();
            lastHeight = stage.getHeight();
            if (imageStage == stage) {
                imageStage = null;
            }
        });
        return stage;
    }

    public void setAnnotation(Annotation annotation) {
        Platform.runLater(() -> {
            this.annotation.set(annotation);
            getComboBox().getItems().clear();
            if (annotation != null) {
                List<ImageReference> images = annotation.getImages();
                if (images != null && !images.isEmpty()) {
                    getComboBox().getItems().addAll(images);
                    getComboBox().getSelectionModel().select(0);
                }
            }
        });

    }

    public ImageView getImageView() {
        if (imageView == null) {
            imageView = new ImageView();
            imageView.setFitWidth(100);
            imageView.setPreserveRatio(true);
            imageView.setSmooth(true);
            imageView.setCache(true);
            imageView.setOnMouseClicked(evt -> {
                if (evt.getClickCount() == 2) { // Pop out on double-click
                    ImageReference item = getComboBox().getSelectionModel().getSelectedItem();
                    Image image = new Image(item.getUrl().toExternalForm());
                    // Reuse the window while it is open; create a new one if it was closed
                    if (imageStage == null) {
                        imageStage = newImageStage();
                    }
                    imageStage.setAnnotation(annotation.get(), image);
                    imageStage.show();
                }
            });
        }
        return imageView;
    }

    public BorderPane getRoot() {
        if (root == null) {
            root = new BorderPane();
            root.setTop(getComboBox());

            ImageView iv = getImageView();
            iv.fitWidthProperty().bind(root.widthProperty());
            iv.fitHeightProperty().bind(root.heightProperty());
            root.setCenter(iv);

        }
        return root;
    }

    /**
     * @param window The pop-out window the toolbar goes in; the save dialog is attached to it
     */
    private ToolBar newToolBar(Window window) {
        Text icon = Icons.SAVE.standardSize();
        String tooltip = toolBox.getI18nBundle().getString("imageview.button.save");
        Button saveBtn = new Button();
        saveBtn.setTooltip(new Tooltip(tooltip));
        saveBtn.setGraphic(icon);
        saveBtn.setOnAction(evt -> saveImage(window));
        return new ToolBar(saveBtn);
    }

    private void saveImage(Window owner) {
        ImageReference item = comboBox.getSelectionModel().getSelectedItem();
        if (item.getUrl() != null) {
            toolBox.getEventBus()
                    .send(new SaveImageMsg(item.getUrl(), owner));
        }
    }

    public ComboBox<ImageReference> getComboBox() {
        if (comboBox == null) {
            comboBox = new ComboBox<>();
            comboBox.setCellFactory(param ->  new ListCell<ImageReference>() {
                @Override
                protected void updateItem(ImageReference item, boolean empty) {
                    super.updateItem(item, empty);
                    if (item == null || empty) {
                        setText(null);
                    }
                    else {
                        String text = item.getDescription() + " [" + item.getFormat() + "]";
                        setText(text);
                    }
                }
            });
            comboBox.setConverter(new StringConverter<ImageReference>() {
                @Override
                public String toString(ImageReference object) {
                    return object == null ? null : object.getDescription() + " [" + object.getFormat() + "]";
                }

                @Override
                public ImageReference fromString(String string) {
                    return null;
                }
            });

            comboBox.getSelectionModel()
                    .selectedItemProperty()
                    .addListener((obs, oldv, newv) -> {
                        Image image = newv == null ? null : new Image(newv.getUrl().toExternalForm(), true);
                        getImageView().setImage(image);
                    });
            comboBox.setMaxWidth(Double.MAX_VALUE);
            //comboBox.setEditable(false);
        }
        return comboBox;
    }

}
