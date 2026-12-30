package com.dsx.ui;

import com.dsx.i18n.T;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.stage.Stage;

/**
 * The window's own title bar, in RYXO's palette instead of the stock Windows one.
 *
 * <p>It carries the same three things the stock bar did - minimise, maximise or restore, and close - plus the title and
 * the mark, and it moves the window when it is dragged and maximises it when it is double-clicked. The stock bar cannot
 * be recoloured from JavaFX, so the window is undecorated and this takes its place; if anything here fails the window
 * keeps the stock bar rather than losing the buttons that close it.
 */
public final class ChromeBar {

    private ChromeBar() { }

    /** Builds the bar for a stage. The caller puts it above the application's root node. */
    public static Region build(Stage stage, java.util.function.Supplier<String> title) {
        Label text = new Label(title.get());
        text.getStyleClass().add("chrome-title");
        text.setMaxWidth(Double.MAX_VALUE);

        Button minimise = chromeButton("\u2013", T.t("Minimise"));
        Button maximise = chromeButton("\u25A1", T.t("Maximise"));
        Button close = chromeButton("\u2715", T.t("Close"));
        close.getStyleClass().add("chrome-close");

        minimise.setOnAction(e -> stage.setIconified(true));
        maximise.setOnAction(e -> stage.setMaximized(!stage.isMaximized()));
        close.setOnAction(e -> stage.fireEvent(new javafx.stage.WindowEvent(stage,
                javafx.stage.WindowEvent.WINDOW_CLOSE_REQUEST)));

        HBox bar = new HBox(8, text, spacer(), minimise, maximise, close);
        bar.getStyleClass().add("chrome-bar");
        bar.setAlignment(Pos.CENTER_LEFT);

        // Drag to move, double-click to maximise - the two things a person does to a title bar without thinking.
        final double[] from = new double[4];
        bar.setOnMousePressed(e -> {
            from[0] = e.getScreenX();
            from[1] = e.getScreenY();
            from[2] = stage.getX();
            from[3] = stage.getY();
        });
        bar.setOnMouseDragged(e -> {
            if (stage.isMaximized()) return;
            stage.setX(from[2] + (e.getScreenX() - from[0]));
            stage.setY(from[3] + (e.getScreenY() - from[1]));
        });
        bar.setOnMouseClicked(e -> {
            if (e.getClickCount() == 2) stage.setMaximized(!stage.isMaximized());
        });
        return bar;
    }


    /**
     * Puts the resize border back. An undecorated window has none, so eight thin strips along the edges and corners do
     * what the operating system used to do: drag one and that edge moves. They are invisible and take no clicks
     * anywhere else, and they stop at the window's own minimum size.
     */
    public static void addResizeHandles(Stage stage, javafx.scene.layout.StackPane host, double minWidth, double minHeight) {
        javafx.scene.layout.Pane layer = new javafx.scene.layout.Pane();
        layer.setPickOnBounds(false);
        String[] spots = {"n", "s", "e", "w", "ne", "nw", "se", "sw"};
        for (String spot : spots) {
            Region grip = new Region();
            grip.setStyle("-fx-background-color: transparent;");
            boolean north = spot.contains("n");
            boolean south = spot.contains("s");
            boolean east = spot.contains("e");
            boolean west = spot.contains("w");
            grip.setCursor(north || south
                    ? (east || west ? javafx.scene.Cursor.NW_RESIZE : javafx.scene.Cursor.N_RESIZE)
                    : (east ? javafx.scene.Cursor.E_RESIZE : javafx.scene.Cursor.W_RESIZE));
            double thickness = 5;
            grip.setPrefWidth(east || west ? thickness : 0);
            grip.setPrefHeight(north || south ? thickness : 0);
            // the strips follow the window's edges: bound to the host's size, anchored by alignment
            if (north) {
                grip.layoutYProperty().bind(javafx.beans.binding.Bindings.createDoubleBinding(() -> 0.0, host.heightProperty()));
                grip.prefWidthProperty().bind(host.widthProperty());
                grip.setMaxHeight(thickness);
            }
            if (south) {
                grip.layoutYProperty().bind(host.heightProperty().subtract(thickness));
                grip.prefWidthProperty().bind(host.widthProperty());
                grip.setMaxHeight(thickness);
            }
            if (west) {
                grip.layoutXProperty().bind(javafx.beans.binding.Bindings.createDoubleBinding(() -> 0.0, host.widthProperty()));
                grip.prefHeightProperty().bind(host.heightProperty());
                grip.setMaxWidth(thickness);
            }
            if (east) {
                grip.layoutXProperty().bind(host.widthProperty().subtract(thickness));
                grip.prefHeightProperty().bind(host.heightProperty());
                grip.setMaxWidth(thickness);
            }
            final boolean n = north, s2 = south, e2 = east, w2 = west;
            final double[] from = new double[6];
            grip.setOnMousePressed(ev -> {
                from[0] = ev.getScreenX();
                from[1] = ev.getScreenY();
                from[2] = stage.getX();
                from[3] = stage.getY();
                from[4] = stage.getWidth();
                from[5] = stage.getHeight();
            });
            grip.setOnMouseDragged(ev -> {
                double dx = ev.getScreenX() - from[0];
                double dy = ev.getScreenY() - from[1];
                double x = from[2], y = from[3], w = from[4], h = from[5];
                if (e2) w = Math.max(minWidth, from[4] + dx);
                if (s2) h = Math.max(minHeight, from[5] + dy);
                if (w2) { w = Math.max(minWidth, from[4] - dx); x = from[2] + (from[4] - w); }
                if (n) { h = Math.max(minHeight, from[5] - dy); y = from[3] + (from[5] - h); }
                stage.setX(x);
                stage.setY(y);
                stage.setWidth(w);
                stage.setHeight(h);
            });
            layer.getChildren().add(grip);
        }
        host.getChildren().add(layer);
    }

    private static Region spacer() {
        Region r = new Region();
        HBox.setHgrow(r, Priority.ALWAYS);
        return r;
    }

    private static Button chromeButton(String glyph, String name) {
        Button b = new Button(glyph);
        b.getStyleClass().add("chrome-button");
        b.setFocusTraversable(false);
        b.setAccessibleText(name);
        return b;
    }
}
