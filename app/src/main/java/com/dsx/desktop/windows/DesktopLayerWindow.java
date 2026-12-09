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
    private static final String DOCK_TITLE = "RYXO Desktop Dock";
    private static final String WIDGET_TITLE = "RYXO Desktop Widgets";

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
        final boolean dockAbove = ctx.settings.getBool("desktop.dock.aboveWindows",
                ctx.settings.getBool("desktop.overlay.aboveWindows", false));
        final boolean widgetsAbove = ctx.settings.getBool("desktop.widgets.aboveWindows",
                ctx.settings.getBool("desktop.overlay.aboveWindows", false));
        Surface dockSurface = overlaySurface(ctx, shell, bounds, DesktopExperience.Surface.DOCK_ONLY, DOCK_TITLE);
        Surface widgetSurface = overlaySurface(ctx, shell, bounds, DesktopExperience.Surface.WIDGETS_ONLY, WIDGET_TITLE);
        // The background instance keeps only its half.
        experience.setSurface(DesktopExperience.Surface.BACKGROUND_ONLY);
        Log.info("desktop layer: dock on its own surface, " + (dockAbove ? "above ordinary windows" : "at desktop level")
                + "; widgets on their own surface, " + (widgetsAbove ? "above ordinary windows" : "at desktop level"));
        stage.addEventHandler(javafx.stage.WindowEvent.WINDOW_HIDDEN, ev -> {
            dockSurface.stage.close();
            widgetSurface.stage.close();
        });
        // Each surface window is fitted to what it draws, so a click that lands on the desktop rather than on the dock
        // or on a widget still reaches the desktop. The fit follows the theme, the widget positions and the displays.
        final javafx.animation.Timeline fitting = new javafx.animation.Timeline(
                new javafx.animation.KeyFrame(javafx.util.Duration.millis(400), ev -> {
                    javafx.geometry.Rectangle2D b = Screen.getPrimary().getVisualBounds();
                    dockSurface.fitToDock(b);
                    widgetSurface.fitToWidgets(b);
                }));
        fitting.setCycleCount(javafx.animation.Animation.INDEFINITE);
        fitting.play();
        Platform.runLater(() -> Platform.runLater(() -> {
            dockSurface.fitToDock(bounds);
            widgetSurface.fitToWidgets(bounds);
            Log.info("desktop layer: " + dockSurface.applied + " for the dock; " + widgetSurface.applied
                    + " for the widgets");
        }));
        stage.addEventHandler(javafx.stage.WindowEvent.WINDOW_HIDDEN, ev -> fitting.stop());

        String surfaceShots = System.getProperty("dsx.captureSurfaces", "");
        if (!surfaceShots.isBlank()) {
            javafx.animation.PauseTransition wait = new javafx.animation.PauseTransition(javafx.util.Duration.seconds(7));
            wait.setOnFinished(e -> {
                dockSurface.snapshotTo(surfaceShots + "-dock.png");
                widgetSurface.snapshotTo(surfaceShots + "-widgets.png");
            });
            wait.play();
        }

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
                    LayerPlacement.Level dockLevel = LayerPlacement.levelFor(dockAbove, false);
                    LayerPlacement.Level widgetLevel = LayerPlacement.levelFor(widgetsAbove, false);
                    long iconHost = DesktopLayer.iconHostHandle();
                    long dock = handleOf(DOCK_TITLE);
                    long widgets = handleOf(WIDGET_TITLE);
                    // Widgets are placed first and the dock is then put on top of them, so where the two ever overlap
                    // the dock band belongs to the dock, while a click on a widget still reaches that widget.
                    if (widgets != 0) DesktopLayer.placeSurface(widgets, widgetLevel == LayerPlacement.Level.ABOVE_WINDOWS);
                    else Log.warn("desktop layer: the widget surface window was not found, so its level was left alone");
                    if (dock != 0) DesktopLayer.placeSurface(dock, dockLevel == LayerPlacement.Level.ABOVE_WINDOWS);
                    else Log.warn("desktop layer: the dock surface window was not found, so its level was left alone");
                    if (dock != 0 && widgets != 0) {
                        DesktopLayer.orderBelow(widgets, dock);
                        Log.info(DesktopLayer.describeOrder(dock, widgets));
                    }
                    Log.info(LayerPlacement.describe(dockLevel, widgetLevel, iconHost));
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
     * One transparent surface for a part of the desktop that has to receive clicks: the dock, or the widgets.
     *
     * <p>The scene inside keeps the size of the whole desktop, and the window is fitted to the part the surface draws
     * (see {@link SurfaceFit}). That combination is what makes the surface take only its own clicks: a full-screen
     * window would swallow every click on the desktop, and two of them would swallow each other's.
     */
    private static Surface overlaySurface(AppContext ctx, Shell shell, javafx.geometry.Rectangle2D bounds,
                                          DesktopExperience.Surface surface, String title) {
        Stage s = new Stage(StageStyle.TRANSPARENT);
        s.setTitle(title);
        DesktopExperience exp = new DesktopExperience(ctx, shell);
        exp.setTheme(themeFor(ctx));
        exp.setSurface(surface);
        StackPane holder = new StackPane(exp);
        holder.setMinSize(bounds.getWidth(), bounds.getHeight());
        holder.setPrefSize(bounds.getWidth(), bounds.getHeight());
        holder.setMaxSize(bounds.getWidth(), bounds.getHeight());
        holder.setPickOnBounds(false);
        exp.setPickOnBounds(false);
        StackPane root = new StackPane(holder);
        StackPane.setAlignment(holder, javafx.geometry.Pos.TOP_LEFT);
        root.setPickOnBounds(false);
        // The root may not claim a minimum size, or the window could never be fitted smaller than the whole desktop.
        root.setMinSize(0, 0);
        Scene scene = new Scene(root, bounds.getWidth(), bounds.getHeight());
        scene.setFill(javafx.scene.paint.Color.TRANSPARENT);
        s.setScene(scene);
        s.setX(bounds.getMinX());
        s.setY(bounds.getMinY());
        s.show();
        return new Surface(s, exp, holder);
    }

    /** The window handle of one of our surfaces, or 0 when the window is not there. */
    private static long handleOf(String title) {
        HWND h = User32.INSTANCE.FindWindow(null, title);
        return h == null ? 0 : com.sun.jna.Pointer.nativeValue(h.getPointer());
    }

    /** One of our surface windows, with the scene that shows the whole desktop through it. */
    private static final class Surface {
        final Stage stage;
        final DesktopExperience exp;
        final StackPane holder;
        SurfaceFit applied = SurfaceFit.none();

        Surface(Stage stage, DesktopExperience exp, StackPane holder) {
            this.stage = stage;
            this.exp = exp;
            this.holder = holder;
        }

        /** Fits the window to the dock band: the dock takes a click, and every other click reaches the desktop. */
        void fitToDock(javafx.geometry.Rectangle2D bounds) {
            apply(SurfaceFit.fit(rectOf(exp.dockNode()), bounds.getWidth(), bounds.getHeight(), 6), bounds);
        }

        /** Fits the window to the widget cards. While one is dragged the window takes the screen, so it can travel. */
        void fitToWidgets(javafx.geometry.Rectangle2D bounds) {
            if (exp.widgetDragActive()) {
                apply(SurfaceFit.full(bounds.getWidth(), bounds.getHeight()), bounds);
                return;
            }
            java.util.List<double[]> rects = new java.util.ArrayList<>();
            for (javafx.scene.Node n : exp.widgetNodes()) {
                if (n.getScene() == null || !n.isVisible()) continue;
                rects.add(rectOf(n));
            }
            apply(SurfaceFit.fit(SurfaceFit.union(rects), bounds.getWidth(), bounds.getHeight(), 16), bounds);
        }

        /** A node's rectangle in desktop coordinates, whatever part of the desktop the window is showing. */
        private double[] rectOf(javafx.scene.Node n) {
            javafx.geometry.Bounds b = n.localToScene(n.getLayoutBounds());
            return new double[]{b.getMinX() - holder.getTranslateX(), b.getMinY() - holder.getTranslateY(),
                    b.getWidth(), b.getHeight()};
        }

        /**
         * Writes exactly what this window shows, region and all, so a capture can prove the dock or the cards are
         * whole inside the fitted window instead of being cut off by it.
         */
        void snapshotTo(String path) {
            try {
                javafx.scene.SnapshotParameters p = new javafx.scene.SnapshotParameters();
                p.setViewport(new javafx.geometry.Rectangle2D(applied.x, applied.y, applied.width, applied.height));
                p.setFill(javafx.scene.paint.Color.TRANSPARENT);
                javafx.scene.image.WritableImage img = holder.snapshot(p, null);
                int w = (int) img.getWidth(), h = (int) img.getHeight();
                java.awt.image.BufferedImage bi = new java.awt.image.BufferedImage(w, h,
                        java.awt.image.BufferedImage.TYPE_INT_ARGB);
                javafx.scene.image.PixelReader pr = img.getPixelReader();
                for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) bi.setRGB(x, y, pr.getArgb(x, y));
                javax.imageio.ImageIO.write(bi, "png", new java.io.File(path));
                Log.info("desktop layer: " + stage.getTitle() + " window captured to " + path + " (" + applied + ")");
            } catch (Exception ex) {
                Log.error("desktop layer: surface capture failed", ex);
            }
        }

        private void apply(SurfaceFit f, javafx.geometry.Rectangle2D bounds) {
            if (f.sameAs(applied)) return;
            applied = f;
            holder.setTranslateX(-f.x);
            holder.setTranslateY(-f.y);
            if (Math.abs(stage.getWidth() - f.width) >= 1) stage.setWidth(f.width);
            if (Math.abs(stage.getHeight() - f.height) >= 1) stage.setHeight(f.height);
            double wx = bounds.getMinX() + f.x, wy = bounds.getMinY() + f.y;
            if (Math.abs(stage.getX() - wx) >= 1) stage.setX(wx);
            if (Math.abs(stage.getY() - wy) >= 1) stage.setY(wy);
        }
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
