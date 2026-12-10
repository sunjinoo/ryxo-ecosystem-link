package com.dsx.tools;

import com.dsx.core.Settings;
import com.dsx.ui.AppContext;
import com.dsx.ui.Shell;
import com.dsx.ui.views.SettingsView;
import javafx.application.Platform;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.image.PixelReader;
import javafx.scene.image.WritableImage;
import javafx.stage.Stage;

import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Draws the real Settings page with the real application context and writes the pixels to a raw RGBA file, so the
 * page can be looked at rather than assumed. The window is the size the runner reports on.
 *
 * Usage: SettingsShot [out.raw] [aiRoot]
 */
public final class SettingsShot {

    public static void main(String[] args) throws Exception {
        Path out = Path.of(args.length > 0 ? args[0] : "/tmp/assistant.raw");
        if (args.length > 1 && !args[1].isBlank()) System.setProperty("dsx.aiRoot", args[1]);
        Path tmp = Files.createTempDirectory("assistant-shot");
        Platform.startup(() -> {
            try {
                AppContext ctx = new AppContext(new Settings(tmp.resolve("settings.json")));
                Stage stage = new Stage();
                Shell shell = new Shell(ctx, stage);
                SettingsView view = new SettingsView(ctx, shell);
                view.onShow();
                Scene scene = new Scene((Parent) view.node(), 1100, 760);
                java.net.URL css = SettingsShot.class.getResource("/app.css");
                if (css != null) {
                    ctx.themeEngine.setAppCss(css.toExternalForm());
                    scene.getStylesheets().add(css.toExternalForm());
                }
                // The real palette comes from the theme engine, which paints its variables onto the scene it registers.
                ctx.themeEngine.register(scene);
                java.util.List<String> themes = com.dsx.theme.Themes.ids();
                if (!themes.isEmpty()) ctx.themeEngine.apply(themes.get(0));
                stage.setScene(scene);
                stage.show();
                Platform.runLater(() -> {
                    try {
                        WritableImage img = scene.snapshot(null);
                        int w = (int) img.getWidth();
                        int h = (int) img.getHeight();
                        PixelReader pr = img.getPixelReader();
                        byte[] buf = new byte[w * h * 4];
                        int i = 0;
                        for (int y = 0; y < h; y++) {
                            for (int x = 0; x < w; x++) {
                                int argb = pr.getArgb(x, y);
                                buf[i++] = (byte) ((argb >> 16) & 0xff);
                                buf[i++] = (byte) ((argb >> 8) & 0xff);
                                buf[i++] = (byte) (argb & 0xff);
                                buf[i++] = (byte) ((argb >>> 24) & 0xff);
                            }
                        }
                        Files.write(out, buf);
                        System.out.println("SHOT " + out + " " + w + "x" + h);
                    } catch (Exception e) {
                        e.printStackTrace();
                    }
                    Platform.exit();
                    System.exit(0);
                });
            } catch (Throwable t) {
                t.printStackTrace();
                System.exit(1);
            }
        });
        Thread.sleep(30000);
    }
}
