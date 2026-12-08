package com.dsx.tools;

import com.dsx.core.Settings;
import com.dsx.metrics.MetricsService;
import com.dsx.overlay.MonitorOverlay;
import javafx.application.Platform;
import javafx.scene.image.PixelReader;
import javafx.scene.image.WritableImage;
import javafx.stage.Stage;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/** Renders the on-screen overlay on a real display and saves it, so it can be looked at rather than assumed. */
public final class OverlayShot {

    public static void main(String[] args) throws Exception {
        Path dir = Files.createTempDirectory("ryxo-overlay");
        Settings settings = new Settings(dir.resolve("settings.json"));
        settings.load();
        String out = args.length > 0 ? args[0] : "/tmp/overlay.png";
        String rows = args.length > 1 ? args[1] : com.dsx.overlay.MonitorOverlay.DEFAULT_ROWS;
        double scale = args.length > 2 ? Double.parseDouble(args[2]) : 1.0;
        settings.set("overlay.rows", rows);
        settings.set("overlay.scale", scale);
        settings.set("overlay.locked", false);
        CountDownLatch done = new CountDownLatch(1);
        Platform.startup(() -> {
            try {
                com.dsx.sensors.SensorHub hub = com.dsx.sensors.SensorHub.standard();
                Stage owner = new Stage();
                MonitorOverlay overlay = new MonitorOverlay(settings);
                overlay.show(owner, hub);
                new Thread(() -> {
                    try { Thread.sleep(4000); } catch (InterruptedException ignored) { }
                    Platform.runLater(() -> {
                        try {
                            Stage s = (Stage) javafx.stage.Window.getWindows().stream()
                                    .filter(w -> w instanceof Stage && ((Stage) w).getTitle().equals("RYXO overlay"))
                                    .findFirst().orElse(null);
                            if (s == null) { System.out.println("overlay window not found"); return; }
                            s.sizeToScene();
                            for (javafx.scene.Node n : ((javafx.scene.layout.VBox) s.getScene().getRoot()).getChildren())
                                if (n instanceof javafx.scene.control.Label l) System.out.println("row: " + l.getText());
                            WritableImage img = s.getScene().snapshot(null);
                            int w = (int) img.getWidth(), h = (int) img.getHeight();
                            BufferedImage bi = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
                            PixelReader pr = img.getPixelReader();
                            for (int y = 0; y < h; y++)
                                for (int x = 0; x < w; x++) bi.setRGB(x, y, pr.getArgb(x, y));
                            ImageIO.write(bi, "png", new File(out));
                            System.out.println("wrote " + out + " " + w + "x" + h);
                        } catch (Exception e) {
                            System.out.println("snapshot failed: " + e);
                        } finally {
                            done.countDown();
                        }
                    });
                }).start();
            } catch (Exception e) {
                System.out.println("overlay failed: " + e);
                done.countDown();
            }
        });
        done.await(25, TimeUnit.SECONDS);
        Platform.exit();
        System.exit(0);
    }
}
