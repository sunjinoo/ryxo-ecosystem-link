package com.dsx.desktop.windows;

import com.dsx.core.Log;
import com.dsx.desktop.DesktopExperience;
import com.dsx.desktop.DesktopThemeSpec;
import com.dsx.desktop.DesktopThemes;
import com.dsx.ui.AppContext;
import com.dsx.ui.Shell;
import com.sun.jna.platform.win32.User32;
import com.sun.jna.platform.win32.WinDef.HWND;
import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.scene.layout.StackPane;
import javafx.stage.Screen;
import javafx.stage.Stage;
import javafx.stage.StageStyle;

/**
 * The desktop layer as a running thing: a borderless window carrying the same theme, clock, widgets and dock the app
 * already draws, reparented into the Windows desktop's own background layer so it appears behind the icons.
 *
 * <p>This reuses {@link DesktopExperience} rather than building a second renderer, which is what keeps the preview in
 * the app and the real desktop from drifting apart: one theme system, two hosts.
 *
 * <p>Windows only. Untested until a Windows run shows it behind the icons with the app's window closed.
 */
public final class DesktopLayerWindow {

    private static final String TITLE = "RYXO Desktop Layer";

    /** The dock and widget surface is a second window, found by this title when its level is set on Windows. */
    private static final String OVERLAY_TITLE = "RYXO Desktop Dock";

    private DesktopLayerWindow() {
    }

    /** Opens the layer on the primary display and attaches it to the desktop. Returns the stage for shutdown. */
    public static Stage open(AppContext ctx, Shell shell) {
        // One layer per machine: a second instance would put a second window in the same place and fight the first.
        java.nio.file.Path pidFile = com.dsx.core.AppPaths.root().resolve("desktop-layer.pid");
        try {
            if (java.nio.file.Files.exists(pidFile)) {
                String previous = java.nio.file.Files.readString(pidFile).trim();
                long pid = Long.parseLong(previous);
                boolean alive = ProcessHandle.of(pid).map(ProcessHandle::isAlive).orElse(false);
                if (alive && pid != ProcessHandle.current().pid()) {
                    Log.warn("desktop layer already running as process " + pid + "; not starting a second one");
                    return null;
                }
            }
            java.nio.file.Files.writeString(pidFile, String.valueOf(ProcessHandle.current().pid()));
        } catch (Exception e) {
            Log.warn("desktop layer: could not read or write the single-instance file: " + Log.describe(e));
        }
        Stage stage = new Stage(StageStyle.UNDECORATED);
        stage.setTitle(TITLE);
        DesktopExperience experience = new DesktopExperience(ctx, shell);
        experience.setTheme(themeFor(ctx));
        StackPane root = new StackPane(experience);
        javafx.geometry.Rectangle2D bounds = Screen.getPrimary().getVisualBounds();
        Scene scene = new Scene(root, bounds.getWidth(), bounds.getHeight());
        stage.setScene(scene);
        stage.setX(bounds.getMinX());
        stage.setY(bounds.getMinY());

        // Displays change: a monitor plugged in or removed, a resolution or scale change, all move the visual bounds.
        // The layer follows instead of keeping the size it opened with, which would leave part of the desktop bare.
        javafx.collections.ListChangeListener<javafx.stage.Screen> screens = c -> {
            javafx.geometry.Rectangle2D b = Screen.getPrimary().getVisualBounds();
            if (b.getWidth() != stage.getWidth() || b.getHeight() != stage.getHeight()
                    || b.getMinX() != stage.getX() || b.getMinY() != stage.getY()) {
                stage.setX(b.getMinX());
                stage.setY(b.getMinY());
                stage.setWidth(b.getWidth());
                stage.setHeight(b.getHeight());
                Log.info("desktop layer: display changed, resized to " + (int) b.getWidth() + "x" + (int) b.getHeight()
                        + " at " + (int) b.getMinX() + "," + (int) b.getMinY());
            }
        };
        Screen.getScreens().addListener(screens);
        stage.addEventHandler(javafx.stage.WindowEvent.WINDOW_HIDDEN, ev -> Screen.getScreens().removeListener(screens));
        stage.show();

        // The dock and the widgets cannot be clicked inside a click-through background, and on Windows that background
        // also sits behind the icon host. They get their own window at desktop level: it takes a click only where the
        // dock or a widget actually draws, and every other click falls through to the desktop. Same theme, same
        // renderer, one instance per surface because a node cannot live in two windows.
        Stage overlay = new Stage(StageStyle.TRANSPARENT);
        overlay.setTitle(OVERLAY_TITLE);
        DesktopExperience front = new DesktopExperience(ctx, shell);
        front.setTheme(themeFor(ctx));
        front.setSurface(DesktopExperience.Surface.OVERLAY_ONLY);
        StackPane frontRoot = new StackPane(front);
        frontRoot.setPickOnBounds(false);
        front.setPickOnBounds(false);
        Scene frontScene = new Scene(frontRoot, bounds.getWidth(), bounds.getHeight());
        frontScene.setFill(javafx.scene.paint.Color.TRANSPARENT);
        overlay.setScene(frontScene);
        overlay.setX(bounds.getMinX());
        overlay.setY(bounds.getMinY());
        overlay.show();
        // The background instance keeps only its half.
        experience.setSurface(DesktopExperience.Surface.BACKGROUND_ONLY);
        final boolean aboveWindows = ctx.settings.getBool("desktop.overlay.aboveWindows", false);
        Log.info("desktop layer: dock and widgets drawn on their own surface, "
                + (aboveWindows ? "set above ordinary windows" : "at desktop level, under ordinary windows"));
        stage.addEventHandler(javafx.stage.WindowEvent.WINDOW_HIDDEN, ev -> overlay.close());
        Screen.getScreens().addListener((javafx.collections.ListChangeListener<javafx.stage.Screen>) c -> {
            javafx.geometry.Rectangle2D b = Screen.getPrimary().getVisualBounds();
            overlay.setX(b.getMinX());
            overlay.setY(b.getMinY());
            overlay.setWidth(b.getWidth());
            overlay.setHeight(b.getHeight());
        });

        String shot = System.getProperty("dsx.captureLayer", "");
        if (!shot.isBlank()) {
            javafx.animation.PauseTransition wait = new javafx.animation.PauseTransition(javafx.util.Duration.seconds(8));
            wait.setOnFinished(e -> {
                try {
                    javafx.scene.image.WritableImage img = scene.snapshot(null);
                    int w = (int) img.getWidth();
                    int h = (int) img.getHeight();
                    java.awt.image.BufferedImage bi = new java.awt.image.BufferedImage(w, h, java.awt.image.BufferedImage.TYPE_INT_ARGB);
                    javafx.scene.image.PixelReader pr = img.getPixelReader();
                    for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) bi.setRGB(x, y, pr.getArgb(x, y));
                    javax.imageio.ImageIO.write(bi, "png", new java.io.File(shot));
                    Log.info("desktop layer: captured to " + shot);
                } catch (Exception ex) {
                    Log.error("desktop layer: capture failed", ex);
                }
            });
            wait.play();
        }
        if (!DesktopLayer.available()) {
            Log.warn("desktop layer: this build is not on Windows, so the layer runs as an ordinary window");
            return stage;
        }
        // The window has to exist before it can be found: look for it on the next pulses rather than immediately.
        final int[] tries = {0};
        Runnable find = new Runnable() {
            @Override
            public void run() {
                HWND hwnd = User32.INSTANCE.FindWindow(null, TITLE);
                if (hwnd == null && ++tries[0] < 40) {
                    Platform.runLater(this);
                    return;
                }
                if (hwnd == null) {
                    Log.error("desktop layer: the window never appeared, so nothing was attached");
                    return;
                }
                long handle = com.sun.jna.Pointer.nativeValue(hwnd.getPointer());
                // What this session actually has, written before the attempt so a refusal can be read afterwards.
                Log.info(DesktopLayer.describe().trim());
                DesktopLayer.Result r = DesktopLayer.attach(handle);
                if (r.ok) Log.info("desktop layer: " + r.message + ", WorkerW 0x" + Long.toHexString(r.workerw));
                else Log.error("desktop layer refused: " + r.message);
                // The dock surface is an ordinary window, not part of the desktop background, so it is placed in the
                // window order rather than attached: desktop level by default, above other windows when asked for.
                if (DesktopLayer.available()) {
                    HWND dockHwnd = User32.INSTANCE.FindWindow(null, OVERLAY_TITLE);
                    if (dockHwnd != null) {
                        DesktopLayer.setDesktopLevel(com.sun.jna.Pointer.nativeValue(dockHwnd.getPointer()), aboveWindows);
                    } else {
                        Log.warn("desktop layer: the dock surface window was not found, so its level was left alone");
                    }
                }
                // Explorer restarting takes the layer with it; notice and put the layer back rather than vanishing.
                javafx.animation.Timeline watch = new javafx.animation.Timeline(
                        new javafx.animation.KeyFrame(javafx.util.Duration.seconds(5), ev -> {
                            if (!DesktopLayer.isAttached(handle)) {
                                DesktopLayer.Result again = DesktopLayer.attach(handle);
                                if (again.ok) {
                                    Log.info("desktop layer: re-attached after losing the background layer: " + again.message);
                                } else {
                                    Log.error("desktop layer: lost the background layer and could not re-attach: " + again.message);
                                }
                            }
                        }));
                watch.setCycleCount(javafx.animation.Animation.INDEFINITE);
                watch.play();
                stage.addEventHandler(javafx.stage.WindowEvent.WINDOW_HIDDEN, ev -> watch.stop());
            }
        };
        Platform.runLater(find);
        stage.setOnCloseRequest(e -> {
            try {
                java.nio.file.Files.deleteIfExists(pidFile);
                HWND hwnd = User32.INSTANCE.FindWindow(null, TITLE);
                if (hwnd != null) DesktopLayer.detach(com.sun.jna.Pointer.nativeValue(hwnd.getPointer()));
            } catch (Throwable t) {
                Log.warn("desktop layer: detach on close failed: " + Log.describe(t));
            }
        });
        return stage;
    }

    /**
     * Deletes the layer's single-instance file. Called on a clean quit, so a stale pid can never block the next start.
     */
    public static void releasePidFile() {
        try {
            java.nio.file.Files.deleteIfExists(com.dsx.core.AppPaths.root().resolve("desktop-layer.pid"));
        } catch (Exception e) {
            Log.warn("desktop layer: could not delete the single-instance file: " + Log.describe(e));
        }
    }

    /** The theme the desktop is set to, matched the same way the Desktop page matches it. */
    static DesktopThemeSpec themeFor(AppContext ctx) {
        String wanted = ctx.settings.getString("desktop.experience.theme", "");
        for (DesktopThemeSpec t : DesktopThemes.ALL) {
            if (t.key().equals(wanted) || String.valueOf(t.number).equals(wanted)) return t;
        }
        return DesktopThemes.ALL.get(0);
    }
}
