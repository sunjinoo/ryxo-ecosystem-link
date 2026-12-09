package com.dsx.tools;

import com.dsx.gaming.InstalledGames;
import com.dsx.ui.views.GamingView;
import javafx.application.Platform;
import javafx.scene.image.PixelReader;
import javafx.scene.image.WritableImage;
import javafx.scene.Scene;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

import javax.imageio.ImageIO;
import java.io.File;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/** Renders the game-confirmation list outside the dialog so it can be looked at. */
public final class GamesDialogShot {

    public static void main(String[] args) throws Exception {
        String out = args.length > 0 ? args[0] : "/tmp/games.png";
        CountDownLatch done = new CountDownLatch(1);
        Platform.startup(() -> {
            try {
                InstalledGames.Report r = new InstalledGames.Report();
                r.candidates.add(candidate("Half-Life", "Steam", "/games/HalfLife", null,
                        List.of("appmanifest_70.acf"), List.of("hl.exe")));
                r.candidates.add(candidate("Fortnite", "Epic", "/games/Fortnite", "FortniteLauncher.exe",
                        List.of("Epic manifest Fortnite.item"), List.of()));
                r.candidates.add(candidate("Portal 2", "Steam", "/games/Portal2", null,
                        List.of("appmanifest_620.acf"), List.of("portal2.exe", "vr.exe", "bin/tools.exe")));
                r.candidates.add(candidate("Old Game", "Steam", "/games/OldGame", null,
                        List.of("appmanifest_1.acf"), List.of()));
                r.notRead.add("GOG Galaxy keeps its library where this build does not read it, so GOG games are not listed");

                List<CheckBox> boxes = new ArrayList<>();
                List<ComboBox<String>> pickers = new ArrayList<>();
                List<InstalledGames.Candidate> cands = new ArrayList<>();
                VBox body = GamingView.detectionBody(r, boxes, pickers, cands);
                body.setStyle("-fx-background-color: #0d1322; -fx-padding: 16;");
                body.setPrefWidth(760);
                Scene scene = new Scene(body);
                var css = GamesDialogShot.class.getResource("/app.css");
                if (css != null) scene.getStylesheets().add(css.toExternalForm());
                Stage stage = new Stage();
                stage.setScene(scene);
                stage.show();
                new Thread(() -> {
                    try { Thread.sleep(2500); } catch (InterruptedException ignored) { }
                    Platform.runLater(() -> {
                        try {
                            WritableImage img = scene.snapshot(null);
                            int w = (int) img.getWidth(), h = (int) img.getHeight();
                            java.awt.image.BufferedImage bi = new java.awt.image.BufferedImage(w, h, java.awt.image.BufferedImage.TYPE_INT_ARGB);
                            PixelReader pr = img.getPixelReader();
                            for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) bi.setRGB(x, y, pr.getArgb(x, y));
                            ImageIO.write(bi, "png", new File(out));
                            System.out.println("wrote " + out + " " + (int) img.getWidth() + "x" + (int) img.getHeight());
                        } catch (Exception e) {
                            System.out.println("snapshot failed: " + e);
                        } finally { done.countDown(); }
                    });
                }).start();
            } catch (Exception e) {
                System.out.println("failed: " + e);
                done.countDown();
            }
        });
        done.await(25, TimeUnit.SECONDS);
        Platform.exit();
        System.exit(0);
    }

    private static InstalledGames.Candidate candidate(String name, String launcher, String dir, String exe,
                                                      List<String> evidence, List<String> found) {
        return new InstalledGames.Candidate(name, launcher, Path.of(dir), exe, evidence, found);
    }
}
