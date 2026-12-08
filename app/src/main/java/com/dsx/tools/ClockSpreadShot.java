package com.dsx.tools;

import com.dsx.desktop.ClockFace;
import com.dsx.desktop.ClockOutlines;
import com.dsx.desktop.DesktopThemeSpec;
import com.dsx.desktop.DesktopThemes;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;

import java.io.File;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * One sheet of real clock faces from real themes: two themes per face, the lightest and the darkest of the themes that
 * carry it, each drawn in its own palette. This is the spread to look at for legibility and clipping.
 */
public final class ClockSpreadShot {

    private static double luma(String hex) {
        String h = hex.replace("#", "");
        double r = Integer.parseInt(h.substring(0, 2), 16);
        double g = Integer.parseInt(h.substring(2, 4), 16);
        double b = Integer.parseInt(h.substring(4, 6), 16);
        return 0.2126 * r + 0.7152 * g + 0.0722 * b;
    }

    public static void main(String[] args) throws Exception {
        String out = args.length > 0 ? args[0] : "/downloads/clock-spread.png";
        Map<ClockOutlines.Face, List<DesktopThemeSpec>> byFace = new EnumMap<>(ClockOutlines.Face.class);
        for (DesktopThemeSpec t : DesktopThemes.ALL) {
            byFace.computeIfAbsent(ClockOutlines.faceOf(t), k -> new ArrayList<>()).add(t);
        }
        Platform.startup(() -> {
            GridPane grid = new GridPane();
            grid.setHgap(14);
            grid.setVgap(12);
            grid.setPadding(new Insets(16));
            grid.setStyle("-fx-background-color: #0A0D14;");
            int col = 0, row = 0;
            for (ClockOutlines.Face face : ClockOutlines.Face.values()) {
                List<DesktopThemeSpec> list = new ArrayList<>(byFace.getOrDefault(face, List.of()));
                list.sort((a, b) -> Double.compare(luma(a.background), luma(b.background)));
                List<DesktopThemeSpec> picks = new ArrayList<>();
                if (!list.isEmpty()) {
                    picks.add(list.get(0));
                    picks.add(list.get(list.size() - 1));
                }
                for (DesktopThemeSpec t : picks) {
                    ClockFace f = new ClockFace(t, 190);
                    f.render(LocalTime.now(), LocalDate.now());
                    StackPane card = new StackPane(f);
                    card.setStyle("-fx-background-color: " + t.background + "; -fx-background-radius: 14;");
                    Label name = new Label(t.key() + " " + t.nameEn + " · " + face.label);
                    name.setStyle("-fx-text-fill: #9FB3C8; -fx-font-size: 10px;");
                    grid.add(new VBox(4, card, name), col, row);
                    col++;
                    if (col == 4) { col = 0; row++; }
                }
            }
            Scene scene = new Scene(grid);
            scene.setFill(Color.web("#0A0D14"));
            grid.applyCss();
            grid.layout();
            javafx.animation.PauseTransition wait = new javafx.animation.PauseTransition(javafx.util.Duration.seconds(1.6));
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
                    System.out.println("clock spread written: " + out + " " + w + "x" + h);
                } catch (Exception ex) {
                    System.out.println("failed: " + ex);
                }
                Platform.exit();
            });
            wait.play();
        });
    }
}
