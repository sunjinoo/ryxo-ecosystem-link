package com.dsx.tools;

import com.dsx.desktop.ClockFace;
import com.dsx.desktop.DesktopThemeSpec;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;

import java.io.File;
import java.time.LocalDate;
import java.time.LocalTime;

/**
 * Draws one clock per outline, from the real ClockFace and the real system time, and writes the sheet to a PNG.
 * Used to look at the shapes side by side: a style that only recolours a ring shows up as the same face twice.
 */
public final class ClockShapesShot {

    public static void main(String[] args) throws Exception {
        String out = args.length > 0 ? args[0] : "/downloads/clock-shapes.png";
        Platform.startup(() -> {
            GridPane grid = new GridPane();
            grid.setHgap(18);
            grid.setVgap(14);
            grid.setPadding(new Insets(18));
            grid.setStyle("-fx-background-color: #0B1220;");
            DesktopThemeSpec.ClockStyle[] styles = {
                    DesktopThemeSpec.ClockStyle.RING_ASTRONOMICAL,
                    DesktopThemeSpec.ClockStyle.GRID_STRICT,
                    DesktopThemeSpec.ClockStyle.NATURAL_GEOMETRIC,
                    DesktopThemeSpec.ClockStyle.THIN_ATMOSPHERIC,
                    DesktopThemeSpec.ClockStyle.BILLBOARD_VERTICAL,
                    DesktopThemeSpec.ClockStyle.ANALOG_SERIF,
                    DesktopThemeSpec.ClockStyle.TIMELINE_DUAL,
                    DesktopThemeSpec.ClockStyle.TYPO_PRECISE,
            };
            int col = 0, row = 0;
            for (DesktopThemeSpec.ClockStyle style : styles) {
                DesktopThemeSpec spec = DesktopThemeSpec.builder(99, "Shot", "لقطة")
                        .palette("#0B1220", "#141B2E", "#22D3EE", "#7C5CFF", "#EAF2FF")
                        .clock(style, "HH:mm").widgets(DesktopThemeSpec.Widget.CLOCK).build();
                ClockFace face = new ClockFace(spec, 220);
                face.render(LocalTime.now(), LocalDate.now());
                Label name = new Label(style.name().toLowerCase(java.util.Locale.ROOT).replace('_', ' '));
                name.setStyle("-fx-text-fill: #9FB3C8; -fx-font-size: 11px;");
                VBox cell = new VBox(6, face, name);
                grid.add(cell, col, row);
                col++;
                if (col == 4) { col = 0; row++; }
            }
            Scene scene = new Scene(grid);
            scene.setFill(Color.web("#0B1220"));
            grid.applyCss();
            grid.layout();
            new javafx.animation.PauseTransition(javafx.util.Duration.seconds(1.5)).play();
            javafx.animation.PauseTransition wait = new javafx.animation.PauseTransition(javafx.util.Duration.seconds(1.5));
            wait.setOnFinished(e -> {
                try {
                    javafx.scene.image.WritableImage img = grid.snapshot(null, null);
                    int w = (int) Math.round(img.getWidth());
                    int h = (int) Math.round(img.getHeight());
                    java.awt.image.BufferedImage bi = new java.awt.image.BufferedImage(w, h, java.awt.image.BufferedImage.TYPE_INT_RGB);
                    for (int y = 0; y < h; y++) {
                        for (int x = 0; x < w; x++) bi.setRGB(x, y, img.getPixelReader().getArgb(x, y));
                    }
                    javax.imageio.ImageIO.write(bi, "png", new File(out));
                    System.out.println("clock shapes written: " + out + " " + w + "x" + h);
                } catch (Exception ex) {
                    System.out.println("failed: " + ex);
                }
                Platform.exit();
            });
            wait.play();
        });
    }
}
