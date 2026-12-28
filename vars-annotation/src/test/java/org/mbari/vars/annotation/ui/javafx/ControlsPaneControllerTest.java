package org.mbari.vars.annotation.ui.javafx;

import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ScrollBar;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Needs a display, so it only runs with <code>FXTESTS=true ./gradlew test</code> */
@EnabledIfEnvironmentVariable(named = "FXTESTS", matches = "true")
public class ControlsPaneControllerTest {

    // Roughly the size of the annotation buttons at 200%
    private static final int NUM_BUTTONS = 17;
    private static final double BUTTON_WIDTH = 94;
    private static final double BUTTON_HEIGHT = 78;
    private static final double MEDIA_HEIGHT = 160;
    private static final double WRAP_LENGTH = 880;
    private static final double TWO_ROWS = 2 * BUTTON_HEIGHT;

    private record Layout(VBox root, FlowPane buttons, ScrollPane scrollPane) {

        boolean isScrolling() {
            return scrollPane.lookupAll(".scroll-bar").stream()
                    .map(ScrollBar.class::cast)
                    .anyMatch(Node::isVisible);
        }

        /** Is all of the button inside the pane, and not covered by a scroll bar? */
        boolean isVisible(Node button) {
            var viewport = scrollPane.lookup(".viewport");
            var area = viewport.localToScene(viewport.getBoundsInLocal());
            var bounds = button.localToScene(button.getLayoutBounds());
            return bounds.getMinX() >= area.getMinX() - 0.5 && bounds.getMaxX() <= area.getMaxX() + 0.5
                    && bounds.getMinY() >= area.getMinY() - 0.5 && bounds.getMaxY() <= area.getMaxY() + 0.5
                    && bounds.getMaxY() <= root.getHeight() + 0.5;
        }

        void scrollTo(double vvalue) {
            scrollPane.setVvalue(vvalue);
            root.layout();
        }

        Node first() {
            return buttons.getChildren().getFirst();
        }

        Node last() {
            return buttons.getChildren().getLast();
        }
    }

    @BeforeAll
    public static void initJavaFx() {
        try {
            Platform.startup(() -> {});
        }
        catch (IllegalStateException e) {
            // Toolkit already running
        }
    }

    private static void onFxThread(Runnable r) throws Exception {
        CompletableFuture.runAsync(r, Platform::runLater).get(10, TimeUnit.SECONDS);
    }

    private static FlowPane buttons() {
        var pane = new FlowPane();
        pane.setPrefWrapLength(WRAP_LENGTH);
        Stream.generate(Button::new).limit(NUM_BUTTONS).forEach(button -> {
            button.setMinSize(BUTTON_WIDTH, BUTTON_HEIGHT);
            button.setMaxSize(BUTTON_WIDTH, BUTTON_HEIGHT);
            pane.getChildren().add(button);
        });
        return pane;
    }

    private static Layout layout(double width, double height) {
        var media = new Region();
        media.setMinHeight(MEDIA_HEIGHT);
        media.setMaxHeight(MEDIA_HEIGHT);
        var buttons = buttons();
        var scrollPane = ControlsPaneController.scrollable(buttons);
        var root = new VBox(media, scrollPane);
        new Scene(root, width, height);
        // The scroll bar takes some width, which may add a row, so it can take more than one pass
        for (int i = 0; i < 3; i++) {
            root.applyCss();
            root.requestLayout();
            root.layout();
        }
        return new Layout(root, buttons, scrollPane);
    }

    @Test
    public void everyButtonIsReachableWhenTheyWrapIntoMoreRowsThanFit() throws Exception {
        onFxThread(() -> {
            for (double width : new double[] {598, 557, 400}) {
                var layout = layout(width, MEDIA_HEIGHT + TWO_ROWS);
                assertTrue(layout.isScrolling(), width + " px");
                assertTrue(layout.isVisible(layout.first()), width + " px");
                assertFalse(layout.isVisible(layout.last()), width + " px");
                layout.scrollTo(1);
                assertTrue(layout.isVisible(layout.last()), width + " px");
            }
        });
    }

    @Test
    public void doesNotScrollWhenThereIsRoom() throws Exception {
        onFxThread(() -> {
            for (double[] size : new double[][] {
                    {WRAP_LENGTH, MEDIA_HEIGHT + TWO_ROWS},
                    {598, MEDIA_HEIGHT + 3 * BUTTON_HEIGHT},
                    {470, MEDIA_HEIGHT + 4 * BUTTON_HEIGHT}}) {
                var layout = layout(size[0], size[1]);
                assertFalse(layout.isScrolling(), size[0] + " px");
                assertTrue(layout.isVisible(layout.first()), size[0] + " px");
                assertTrue(layout.isVisible(layout.last()), size[0] + " px");
            }
        });
    }

    /** JavaFX may blank out the annotation table when graphics memory runs low, so don't use more of it than needed */
    @Test
    public void doesNotCacheTheButtonsAsAnImage() throws Exception {
        onFxThread(() -> assertFalse(layout(WRAP_LENGTH, 600).scrollPane().lookup(".viewport").isCache()));
    }

    /** The minimum sizes determine how much room is left for the concept buttons */
    @Test
    public void isSizedAndPlacedLikeTheButtonsOnTheirOwn() throws Exception {
        onFxThread(() -> {
            var layout = layout(WRAP_LENGTH, 600);
            var alone = buttons();
            var root = new VBox(alone);
            new Scene(root, WRAP_LENGTH, 600);
            root.applyCss();
            root.layout();
            assertEquals(alone.minHeight(-1), layout.scrollPane().minHeight(-1));
            assertEquals(alone.minWidth(-1), layout.scrollPane().minWidth(-1));
            for (int i = 0; i < NUM_BUTTONS; i++) {
                var expected = alone.getChildren().get(i);
                var button = layout.buttons().getChildren().get(i);
                assertEquals(expected.localToScene(expected.getBoundsInLocal()).getMinX(),
                        button.localToScene(button.getBoundsInLocal()).getMinX());
                assertEquals(expected.localToScene(expected.getBoundsInLocal()).getMinY() + MEDIA_HEIGHT,
                        button.localToScene(button.getBoundsInLocal()).getMinY());
            }
        });
    }
}
