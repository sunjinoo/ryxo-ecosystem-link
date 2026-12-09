package com.dsx.tools;

import javafx.application.Platform;
import javafx.event.Event;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ScrollPane;
import javafx.scene.input.ScrollEvent;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

/**
 * Why a rail inside a scroll pane does not move on the wheel.
 *
 * <p>Builds the rail's exact shape - a tall VBox of buttons inside a ScrollPane that is fit-to-width, pannable, has no
 * horizontal bar, and whose content minimum height is bound to the viewport height - puts it in a 720 px window, and
 * fires a real wheel event at the middle of the pane. It prints the scroll range and the value before and after for two
 * configurations: with that minimum-height binding, and without it. The one that moves is the one that can ship.
 */
public final class RailWheelTest {

    public static void main(String[] args) {
        Platform.startup(() -> {
            run(true);
            run(false);
            Platform.exit();
        });
    }

    private static void run(boolean bindMinHeight) {
        VBox rail = new VBox(2);
        for (int i = 0; i < 25; i++) {
            Button b = new Button("item " + i);
            b.setMaxWidth(Double.MAX_VALUE);
            b.setMinHeight(33);
            b.setPrefHeight(33);
            rail.getChildren().add(b);
        }
        ScrollPane sp = new ScrollPane(rail);
        sp.setFitToWidth(true);
        sp.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        sp.setVbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);
        sp.setPannable(true);
        sp.setPrefWidth(228);
        sp.setMinWidth(228);
        sp.setMaxWidth(228);
        if (bindMinHeight) {
            rail.minHeightProperty().bind(javafx.beans.binding.Bindings.createDoubleBinding(
                    () -> Math.max(0, sp.getViewportBounds().getHeight()), sp.viewportBoundsProperty()));
        }
        BorderPane root = new BorderPane();
        root.setLeft(sp);
        Stage stage = new Stage();
        stage.setScene(new Scene(root, 1024, 720));
        stage.show();

        // one layout pass, then read the numbers, fire a wheel notch, read again
        Platform.runLater(() -> {
            double before = sp.getVvalue();
            double contentH = rail.getLayoutBounds().getHeight();
            double viewportH = sp.getViewportBounds().getHeight();
            for (int i = 0; i < 3; i++) {
                // a real wheel notch: 40 px of vertical delta, negative because the wheel goes up, fired at the pane
                ScrollEvent ev = new ScrollEvent(ScrollEvent.SCROLL,
                        100, 300, 100, 300, false, false, false, false, false, false,
                        0, 40 * 3, 0, 40 * 3,
                        ScrollEvent.HorizontalTextScrollUnits.NONE, 0,
                        ScrollEvent.VerticalTextScrollUnits.NONE, 0,
                        0, null);
                Event.fireEvent(sp, ev);
            }
            double after = sp.getVvalue();
            System.out.println("minHeightBound=" + bindMinHeight
                    + " contentHeight=" + Math.round(contentH)
                    + " viewportHeight=" + Math.round(viewportH)
                    + " vvalueBefore=" + String.format("%.3f", before)
                    + " vvalueAfterWheel=" + String.format("%.3f", after)
                    + " vmax=" + String.format("%.3f", sp.getVmax())
                    + (after > before + 0.001 ? "  SCROLLED" : "  DID-NOT-SCROLL"));
            stage.hide();
        });
    }
}
