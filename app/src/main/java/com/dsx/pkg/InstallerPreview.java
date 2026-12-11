package com.dsx.pkg;

import com.dsx.i18n.T;

import javafx.animation.PauseTransition;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.image.PixelReader;
import javafx.scene.image.WritableImage;
import javafx.stage.Stage;
import javafx.util.Duration;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.nio.file.Path;
import java.util.List;

/**
 * Opens the installer window on its own, without the application around it, so the window can be looked at and
 * captured before the installer is wired into the shipped launcher. Arguments: --folder=PATH, --target=PATH,
 * --step=1|2, --size=WxH, --snapshot=PATH, --delay=SECONDS.
 */
public final class InstallerPreview {

    public static void main(String[] args) { Application.launch(App.class, args); }

    /** A nested Application: the launcher refuses a main class that extends Application without the modules. */
    public static final class App extends Application {
    @Override
    public void start(Stage stage) {
        List<String> args = getParameters().getRaw();
        Path folder = Path.of(arg(args, "--folder", "/downloads/installer-demo"));
        Path target = Path.of(arg(args, "--target", InstallerWindow.defaultTarget().toString()));
        int step = Integer.parseInt(arg(args, "--step", "1"));
        String size = arg(args, "--size", "1280x800");
        String shot = arg(args, "--snapshot", null);
        double delay = Double.parseDouble(arg(args, "--delay", "2.2"));

        // preview only: an extra publisher key so a locally made package can be opened for its parts list
        String devTrust = com.dsx.core.BuildFlags.testProperty("dsx.pkg.devTrustFile", null);
        if (devTrust != null && !devTrust.isBlank()) {
            try {
                String b64 = java.nio.file.Files.readString(Path.of(devTrust)).trim();
                InstallerWindow.extraTrust(List.of(RyxoPackage.publicKey(java.util.Base64.getDecoder().decode(b64))));
            } catch (Exception e) {
                System.out.println("preview trust key not loaded: " + e);
            }
        }

        int w = 1280, h = 800;
        int x = size.indexOf('x');
        if (x > 0) {
            try {
                w = Integer.parseInt(size.substring(0, x).trim());
                h = Integer.parseInt(size.substring(x + 1).trim());
            } catch (NumberFormatException ignored) { }
        }

        String keyFile = com.dsx.core.BuildFlags.testProperty("dsx.pkg.keyFile", null);
        if (keyFile != null && !keyFile.isBlank()) InstallerWindow.packageKey(Path.of(keyFile));

        Parent root = InstallerWindow.build(folder, target, step);
        Scene scene = new Scene(root, w, h);
        stage.setScene(scene);
        stage.setTitle(T.t("RYXO installer"));
        stage.setMinWidth(InstallerWindow.MIN_WIDTH);
        stage.setMinHeight(InstallerWindow.MIN_HEIGHT);
        stage.show();

        if (shot != null) {
            PauseTransition wait = new PauseTransition(Duration.seconds(delay));
            wait.setOnFinished(e -> {
                save(scene, Path.of(shot));
                Platform.exit();
            });
            wait.play();
        }
    }
    }

    private static void save(Scene scene, Path out) {
        try {
            WritableImage img = scene.snapshot(null);
            int w = (int) img.getWidth(), h = (int) img.getHeight();
            BufferedImage bi = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
            PixelReader pr = img.getPixelReader();
            for (int y = 0; y < h; y++) {
                for (int x = 0; x < w; x++) bi.setRGB(x, y, pr.getArgb(x, y));
            }
            java.nio.file.Files.createDirectories(out.getParent());
            ImageIO.write(bi, "png", out.toFile());
            System.out.println("installer snapshot written to " + out + " (" + w + "x" + h + ")");
        } catch (Exception e) {
            System.out.println("could not write the installer snapshot: " + e);
        }
    }

    private static String arg(List<String> args, String name, String fallback) {
        for (String a : args) if (a.startsWith(name + "=")) return a.substring(name.length() + 1);
        return fallback;
    }
}
