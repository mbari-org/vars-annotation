// java
package org.mbari.vars.annotation.ui.javafx.mediadialog;

import io.reactivex.rxjava3.disposables.Disposable;
import javafx.application.Platform;
import javafx.beans.value.ChangeListener;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Insets;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import org.mbari.vars.annotation.etc.jdk.Loggers;
import org.mbari.vars.annotation.ui.Initializer;
import org.mbari.vars.vampiresquid.sdk.r1.models.Media;
import org.mbari.vars.annotation.ui.UIToolBox;
import org.mbari.vars.annotation.ui.javafx.shared.DateTimePickerController;
import org.mbari.vars.annotation.ui.messages.ReloadServicesMsg;
import org.mbari.vars.annotation.ui.util.FXMLUtils;
import org.mbari.vars.annotation.ui.util.JFXUtilities;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.ResourceBundle;
import java.util.UUID;
import java.util.function.Predicate;
import java.util.stream.Collectors;

/**
 * @author Brian Schlining
 * @since 2017-05-30T15:01:00
 */
public class VideoBrowserPaneController {

    private final BorderPane root;
    private final UIToolBox toolBox;
    private DateTimePickerController fromDateController;
    private DateTimePickerController toDateController;
    private ListView<String> cameraIdListView;
    private ListView<String> videoSequenceListView;
    private ListView<String> videoListView;
    private ListView<Media> mediaListView;
    private StackPane centerPane;
    private Pane topPane;
    private Slider timeSlider;
    private Label fromLabel = new Label();
    private Label toLabel = new Label();
    private final ResourceBundle uiBundle;
    private MediaPaneController mediaPaneController;
    private final Loggers log = new Loggers(getClass());

    // New fields for filtering
    private TextField sequenceFilterTextField;
    private Button clearSequenceFilterButton;
    private ObservableList<String> allVideoSequences = FXCollections.observableArrayList();

    private final Disposable reloadSubscription;

    /**
     * What is selected in each column of the browser, so it can be restored in a new instance.
     * Any value can be null.
     */
    public record Selection(String cameraId, String videoSequenceName, String videoName, UUID videoReferenceUuid) {}

    public VideoBrowserPaneController(UIToolBox toolBox, ResourceBundle uiBundle) {
        this.toolBox = toolBox;
        this.uiBundle = uiBundle;
        fromLabel.setText(uiBundle.getString("mediadialog.fromlabel"));
        toLabel.setText(uiBundle.getString("mediadialog.tolabel"));
        root = new BorderPane(getCenterPane());
        // root.setTop(getTopPane()); // Not used yet
        root.setRight(getMediaPaneController().getRoot());
        reloadSubscription = toolBox.getEventBus()
                .toObserverable()
                .ofType(ReloadServicesMsg.class)
                .subscribe(msg -> loadCameraIds());
    }

    /**
     * Stops listening to the event bus. Call this when the UI is no longer used, otherwise the
     * event bus keeps this instance (and its UI) alive.
     */
    public void dispose() {
        reloadSubscription.dispose();
    }

    public Selection getSelection() {
        Media media = getMediaListView().getSelectionModel().getSelectedItem();
        return new Selection(getCameraIdListView().getSelectionModel().getSelectedItem(),
                getVideoSequenceListView().getSelectionModel().getSelectedItem(),
                getVideoListView().getSelectionModel().getSelectedItem(),
                media == null ? null : media.getVideoReferenceUuid());
    }

    /**
     * Selects the camera, video sequence, video and media in turn. Each column is loaded
     * asynchronously after the one before it is selected, so each value is selected once its
     * column has been filled. The chain stops at the first value that is null or no longer exists.
     */
    public void restoreSelection(Selection selection) {
        if (selection == null || selection.cameraId() == null) {
            return;
        }
        selectWhenLoaded(getCameraIdListView(), selection.cameraId()::equals, () -> {
            if (selection.videoSequenceName() == null) return;
            selectWhenLoaded(getVideoSequenceListView(), selection.videoSequenceName()::equals, () -> {
                if (selection.videoName() == null) return;
                selectWhenLoaded(getVideoListView(), selection.videoName()::equals, () -> {
                    if (selection.videoReferenceUuid() == null) return;
                    selectWhenLoaded(getMediaListView(),
                            m -> Objects.equals(m.getVideoReferenceUuid(), selection.videoReferenceUuid()),
                            () -> {});
                });
            });
        });
    }

    /**
     * Once the list view is filled, selects the first item that matches. beforeSelect runs just
     * before the item is selected, so the next column can start waiting for the load that the
     * selection starts. Empty lists are skipped: columns are cleared while the previous one loads.
     */
    private <T> void selectWhenLoaded(ListView<T> listView, Predicate<T> matches, Runnable beforeSelect) {
        ChangeListener<ObservableList<T>> listener = new ChangeListener<>() {
            @Override
            public void changed(javafx.beans.value.ObservableValue<? extends ObservableList<T>> obs,
                                ObservableList<T> oldItems,
                                ObservableList<T> items) {
                if (items == null || items.isEmpty()) {
                    return;
                }
                listView.itemsProperty().removeListener(this);
                items.stream()
                        .filter(matches)
                        .findFirst()
                        .ifPresent(item -> {
                            beforeSelect.run();
                            listView.getSelectionModel().select(item);
                        });
            }
        };
        listView.itemsProperty().addListener(listener);
        listener.changed(listView.itemsProperty(), null, listView.getItems());
    }

    public StackPane getCenterPane() {
        if (centerPane == null) {
            HBox boxCenter = new HBox(getCameraIdListView(),
                    getVideoSequencePane(),
                    getVideoListView(),
                    getMediaListView());
            boxCenter.setSpacing(8);
            centerPane = new StackPane(boxCenter);
            StackPane.setMargin(boxCenter, new Insets(8));
        }
        return centerPane;
    }

    public void clearFilters() {
        getSequenceFilterTextField().setText("");
        applySequenceFilter("");
    }

    private VBox getVideoSequencePane() {
        // VBox that contains the filter combobox (+ clear button) and the list view
        HBox filterRow = new HBox(getSequenceFilterTextField(), getClearSequenceFilterButton());
        filterRow.setSpacing(4);
        VBox vbox = new VBox(filterRow, getVideoSequenceListView());
        vbox.setSpacing(6);
        return vbox;
    }

    private TextField getSequenceFilterTextField() {
        if (sequenceFilterTextField == null) {
            sequenceFilterTextField = new TextField();
            sequenceFilterTextField.setEditable(true);
            sequenceFilterTextField.setPromptText("Filter sequences...");
            sequenceFilterTextField.setMinWidth(200);

            // When the editor text changes, apply the filter
            sequenceFilterTextField.textProperty().addListener((obs, oldVal, newVal) -> {
                applySequenceFilter(newVal);
                if (newVal != null && !newVal.isEmpty()) {
                    getClearSequenceFilterButton().getStyleClass().add(JFXUtilities.CSS_ATTENTION_BUTTON);
                }
                else {
                    getClearSequenceFilterButton().getStyleClass().remove(JFXUtilities.CSS_ATTENTION_BUTTON);
                }
            });

        }
        return sequenceFilterTextField;
    }

    private Button getClearSequenceFilterButton() {
        if (clearSequenceFilterButton == null) {
            clearSequenceFilterButton = new Button("✕");
            clearSequenceFilterButton.setTooltip(new Tooltip("Clear filter"));
            clearSequenceFilterButton.setOnAction(e -> {
                clearFilters();
            });
        }
        return clearSequenceFilterButton;
    }

    private void applySequenceFilter(String filter) {
        String f = filter == null ? "" : filter.trim().toLowerCase();
        if (f.isEmpty()) {
            // show all
            Platform.runLater(() -> {
                getVideoSequenceListView().setItems(FXCollections.observableArrayList(allVideoSequences));
                // if only one, select it
                if (allVideoSequences.size() == 1) {
                    getVideoSequenceListView().getSelectionModel().select(0);
                }
            });
        } else {
            List<String> filtered = allVideoSequences.stream()
                    .filter(s -> s.toLowerCase().contains(f))
                    .collect(Collectors.toList());
            Platform.runLater(() -> {
                getVideoSequenceListView().setItems(FXCollections.observableArrayList(filtered));
                if (filtered.size() == 1) {
                    getVideoSequenceListView().getSelectionModel().select(0);
                } else {
                    getVideoSequenceListView().getSelectionModel().clearSelection();
                }
            });
        }
    }

    public Pane getTopPane() {
        if (topPane == null) {
            HBox hBox = new HBox(fromLabel,
                    getFromDateController().getRoot(),
                    toLabel,
                    getToDateController().getRoot());
            topPane = new VBox(hBox, getTimeSlider());
        }
        return topPane;

    }

    public DateTimePickerController getFromDateController() {
        if (fromDateController == null) {
            fromDateController = new DateTimePickerController();
        }
        return fromDateController;
    }

    public DateTimePickerController getToDateController() {
        if (toDateController == null) {
            toDateController = new DateTimePickerController();
        }
        return toDateController;
    }

    private void loadCameraIds() {
        // Populate the cameraIds
        toolBox.getServices()
                .mediaService()
                .findAllCameraIds()
                .thenAccept(cameras -> {
                    Platform.runLater(() -> {
                        if (cameraIdListView != null) {
                            cameraIdListView.setItems(FXCollections.observableArrayList(cameras));
                        }
                    });
                });
    }

    public ListView<String> getCameraIdListView() {
        if (cameraIdListView == null) {
            cameraIdListView = new ListView<>();
            cameraIdListView.getSelectionModel().setSelectionMode(SelectionMode.SINGLE);

            // Populate the cameraIds
            loadCameraIds();

            // When a camera_id is selected set the next list to all the videosequence names
            // for that camera_id.
            cameraIdListView.getSelectionModel()
                    .selectedItemProperty()
                    .addListener(((observable, oldValue, newValue) -> {
                        toolBox.getServices()
                                .mediaService()
                                .findVideoSequenceNamesByCameraId(newValue)
                                .thenAccept(vs -> Platform.runLater(() -> {
                                    // keep master list and apply current filter
                                    allVideoSequences.setAll(vs);
                                    applySequenceFilter(sequenceFilterTextField == null ? "" : sequenceFilterTextField.getText());
                                    if (vs.size() == 1) {
                                        getVideoSequenceListView().getSelectionModel().select(0);
                                    }
                                }));
                    }));

        }
        return cameraIdListView;
    }

    public ListView<String> getVideoSequenceListView() {
        if (videoSequenceListView == null) {
            videoSequenceListView = new ListView<>();
            videoSequenceListView.getSelectionModel().setSelectionMode(SelectionMode.SINGLE);

            // When a video sequence is selected set the next list to all the video names
            // available in the video sequence
            videoSequenceListView.getSelectionModel()
                    .selectedItemProperty()
                    .addListener((obs, oldValue, newValue) -> {
                        toolBox.getServices()
                                .mediaService()
                                .findVideoNamesByVideoSequenceName(newValue)
                                .thenAccept(vs -> Platform.runLater(() -> {
                                    getVideoListView().setItems(FXCollections.observableArrayList(vs));
                                    if (vs.size() == 1) {
                                        getVideoListView().getSelectionModel().select(0);
                                    }
                                }));
                    });

            videoSequenceListView.getSelectionModel()
                    .selectedItemProperty()
                    .addListener(obs ->  getVideoListView().setItems(FXCollections.emptyObservableList()));
        }
        return videoSequenceListView;
    }

    public ListView<String> getVideoListView() {
        if (videoListView == null) {
            videoListView = new ListView<>();
            videoListView.getSelectionModel().setSelectionMode(SelectionMode.SINGLE);

            // When a video is selected
            videoListView.getSelectionModel()
                    .selectedItemProperty()
                    .addListener((obs, oldValue, newValue) -> {
                        if (newValue != null) {
                            toolBox.getServices()
                                    .mediaService()
                                    .findByVideoName(newValue)
                                    .thenAccept(vs -> JFXUtilities.runOnFXThread(() -> {
                                        getMediaListView().setItems(FXCollections.observableArrayList(vs));
                                        if (vs.size() == 1) {
                                            getMediaListView().getSelectionModel().select(0);
                                        }
                                    }));
                        }
                        else {
                            JFXUtilities.runOnFXThread(() -> getMediaListView().setItems(FXCollections.emptyObservableList()));
                        }
                    });

            videoListView.getSelectionModel()
                    .selectedItemProperty()
                    .addListener(obs -> getMediaListView().setItems(FXCollections.emptyObservableList()));
        }
        return videoListView;
    }

    public ListView<Media> getMediaListView() {
        if (mediaListView == null) {
            mediaListView = new ListView<>();
            mediaListView.getSelectionModel()
                    .setSelectionMode(SelectionMode.SINGLE);
            mediaListView.setCellFactory(lv -> new MediaCell());

            mediaListView.getSelectionModel()
                    .selectedItemProperty()
                    .addListener((obs, oldValue, newValue) -> {
                        getMediaPaneController().setMedia(newValue, toolBox.getServices().annotationService());
                    });

            mediaListView.getSelectionModel()
                    .selectedItemProperty()
                    .addListener(obs -> getMediaPaneController().setMedia(null, toolBox.getServices().annotationService()));
        }
        return mediaListView;
    }

    public BorderPane getRoot() {
        return root;
    }

    public Slider getTimeSlider() {
        if (timeSlider == null) {
            timeSlider = new Slider();
            // TODO this was for JFXSLider, can we don something like this in JavafX?
//            timeSlider.setIndicatorPosition(JFXSlider.IndicatorPosition.RIGHT);
//            timeSlider.setValueFactory(slider ->
//                new StringBinding() {
//                    @Override
//                    protected String computeValue() {
//                        Instant timestamp  = getFromDateController().getTimestamp();
//                        return timestamp.toString();
//                    }
//                });

        }
        return timeSlider;
    }

    public MediaPaneController getMediaPaneController() {
        if (mediaPaneController == null) {
            ResourceBundle i18n = Initializer.getToolBox().getI18nBundle();
            mediaPaneController = FXMLUtils.newInstance(MediaPaneController.class,
                    "/fxml/MediaPane.fxml",
                    i18n);
        }
        return mediaPaneController;
    }

    class MediaCell extends ListCell<Media> {
        private final Label label = new Label();
        @Override
        protected void updateItem(Media item, boolean empty) {
            super.updateItem(item, empty);

            if (item == null) {
                label.setText("");
                setTooltip(null);
            }
            else {
                String uri = item.getUri().toString();
                label.setText(uri);
                setTooltip(new Tooltip(uri));
            }
            setGraphic(label);

        }
    }

    public Optional<Media> getSelectedMedia() {
        return Optional.ofNullable(getMediaPaneController().getMedia());
    }


}