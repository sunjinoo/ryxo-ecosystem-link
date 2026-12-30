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
