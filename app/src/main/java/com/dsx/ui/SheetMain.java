package com.dsx.ui;

import com.dsx.i18n.T;
import com.dsx.theme.Theme;
import com.dsx.theme.Themes;
import com.dsx.ui.components.ThemePreview;
import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.image.PixelReader;
import javafx.scene.image.WritableImage;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.VBox;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;

/**
 * Renders a contact sheet of theme previews to a PNG, so a set of compositions can be looked at side by side
 * before anything is shown to anyone. Internal tool: not part of the product's interface.
 */
public final class SheetMain {

    private SheetMain() { }

    public static void main(String[] args) throws Exception {
        String out = args.length > 0 ? args[0] : "/tmp/sheet.png";
        int count = args.length > 1 ? Integer.parseInt(args[1]) : 12;
        int cols = args.length > 2 ? Integer.parseInt(args[2]) : 4;
        double cw = args.length > 3 ? Double.parseDouble(args[3]) : 460;
        double ch = args.length > 4 ? Double.parseDouble(args[4]) : 196;
        boolean components = args.length > 5 && "parts".equals(args[5]);

        Platform.startup(() -> { });
        CountDownLatch done = new CountDownLatch(1);
        Platform.runLater(() -> {
            try {
                List<Theme> pool = new ArrayList<>();
                for (Theme t : Themes.library()) {
                    if (components == "component".equals(t.scope)) pool.add(t);
                }
                List<Theme> picks = new ArrayList<>();
                String palettes = com.dsx.core.BuildFlags.testProperty("dsx.sheetPalettes", null);
                String perArch = com.dsx.core.BuildFlags.testProperty("dsx.sheetArchetypes", null);
                String only = com.dsx.core.BuildFlags.testProperty("dsx.sheetArchOnly", null);
                if (only != null) {
                    int want = Integer.parseInt(only);
                    for (Theme t : pool) {
                        if (ThemePreview.archetypeOf(t) == want) { picks.add(t); break; }
                    }
                } else if (perArch != null) {
                    // one reference render per composition archetype, for a browser implementation to match
                    for (int a = 0; a < ThemePreview.ARCHETYPES; a++) {
                        for (Theme t : pool) {
                            if (ThemePreview.archetypeOf(t) == a) { picks.add(t); break; }
                        }
                    }
                } else if (palettes != null) {
                    // one entry from each named palette, walking the shape axis as the palette index advances
                    int i = 0;
                    for (String part : palettes.split(",")) {
                        int pi = Integer.parseInt(part.trim());
                        // choose the shape whose composition differs from the previous card's, so a sheet
                        // spanning palettes also spans compositions instead of repeating one layout
                        int want = i % ThemePreview.ARCHETYPES;
                        int si = Math.floorMod((want - 5 * pi) * 3, 8);
                        int idx = pi * 12 + si;
                        if (idx < pool.size()) picks.add(pool.get(idx));
                        i++;
                    }
                } else if (com.dsx.core.BuildFlags.testProperty("dsx.sheetStep", null) != null) {
                    int step = Integer.parseInt(com.dsx.core.BuildFlags.testProperty("dsx.sheetStep", null));
                    for (int i = 0; i < count && i * step < pool.size(); i++) picks.add(pool.get(i * step));
                } else {
                    // consecutive entries: exactly what a visitor sees when they scroll the grid
                    for (int i = 0; i < count && i < pool.size(); i++) picks.add(pool.get(i));
                }

                GridPane grid = new GridPane();
                grid.setHgap(12);
                grid.setVgap(10);
                grid.setStyle("-fx-background-color: #0d1014; -fx-padding: 14;");
                for (int i = 0; i < picks.size(); i++) {
                    Theme t = picks.get(i);
                    ThemePreview p = new ThemePreview(t, cw, ch);
                    p.drawOnce();
                    Label name = new Label(t.name);
                    name.setStyle("-fx-text-fill: #e6ebf2; -fx-font-size: 12px;");
                    Label arch = new Label(T.fmt("composition {0}", String.valueOf(ThemePreview.archetypeOf(t) + 1)) + "  ·  " + t.scope);
                    arch.setStyle("-fx-text-fill: #8d97a6; -fx-font-size: 10px;");
                    grid.add(new VBox(4, p, name, arch), i % cols, i / cols);
                }
                Scene scene = new Scene(grid);
                grid.applyCss();
                grid.layout();
                WritableImage img = scene.snapshot(null);
                BufferedImage bi = new BufferedImage((int) img.getWidth(), (int) img.getHeight(),
                        BufferedImage.TYPE_INT_ARGB);
                PixelReader pr = img.getPixelReader();
                for (int y = 0; y < bi.getHeight(); y++) {
                    for (int x = 0; x < bi.getWidth(); x++) bi.setRGB(x, y, pr.getArgb(x, y));
                }
                ImageIO.write(bi, "png", new File(out));
                System.out.println("sheet written: " + out + " (" + picks.size() + " previews)");
            } catch (Exception e) {
                e.printStackTrace();
            }
            done.countDown();
        });
        done.await();
        Platform.exit();
    }
}
