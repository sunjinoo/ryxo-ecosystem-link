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
    /** The colour a surface window is keyed out at when the session cannot do per-pixel transparency. */
    private static final String TRANSPARENT_KEY_CSS = "#FF00FE";
    private static final int TRANSPARENT_KEY_RGB = 0xFF00FE;

    /** The dock and widget surface is a second window, found by this title when its level is set on Windows. */
    private static final String DOCK_TITLE = "RYXO Desktop Dock";

    /**
     * The title of the window the dock and the themed widgets are drawn in. Anything that has to act on that window
     * from outside - pass-through, which finds it by title - asks here instead of spelling the name itself, because
     * the two surfaces are one window and a second spelling is how "RYXO Desktop Widgets" came to name nothing.
     */
    public static String surfaceTitle() { return DOCK_TITLE; }

    /**
     * The experiences this process has running: the background, the dock surface and the widget surface. A theme change
     * is applied to these in place, so it never has to close and reopen the windows to show a new theme.
     */
    private static final java.util.List<DesktopExperience> LIVE = new java.util.concurrent.CopyOnWriteArrayList<>();

    /**
     * The windows this layer put on the screen, so its liveness can be answered by a surface instead of by the
     * background.
     *
     * <p>The background stage is not the layer any more: it no longer reparents into Explorer and hides itself the
     * moment the start finishes (see {@link #open}), while the dock and widget surface stays up. Asking the background
     * whether the layer is up therefore answered "no" on every Windows run, so every desktop change opened a whole new
     * layer, built a second dock window and left the first one behind. The surfaces are what is on the screen, so they
     * are what is asked.
     */
    private static final java.util.List<Surface> LIVE_SURFACES = new java.util.concurrent.CopyOnWriteArrayList<>();

    private DesktopLayerWindow() {
    }

    /**
     * Whether any surface of this layer is on the screen. This is the question a desktop change has to ask: if one is,
     * the theme is given to it; if none is, the layer is opened.
     */
    public static boolean up() {
        for (Surface s : LIVE_SURFACES) {
            try {
                if (s.stage != null && s.stage.isShowing()) return true;
            } catch (Throwable t) {
                Log.warn("desktop layer: a surface could not be asked whether it is showing: " + Log.describe(t));
            }
        }
        return false;
    }

    /**
     * Closes every surface of this layer and forgets them, for the switch being turned off and for shutdown. The
     * background stage's own close does not do this: on the attach path it returns before closing the surfaces, which is
     * how the dock could outlive the switch.
     */
    public static void closeAll() {
        int closed = closeSurfaces("closed with the layer");
        LIVE.clear();
        if (closed > 0) Log.info("desktop layer: " + closed + " surface window(s) closed, so no dock or widget window"
                + " outlives the layer");
    }

    /**
     * Closes the surface windows this process made and forgets them. Called before a new layer is built, so a session
     * cannot accumulate dock windows: before this, every desktop change made a new one and left the old one drawing the
     * previous theme underneath it.
     */
    private static int closeSurfaces(String why) {
        int closed = 0;
        for (Surface s : LIVE_SURFACES) {
            try {
                if (s.stage != null) {
                    s.stage.close();
                    closed++;
                }
            } catch (Throwable t) {
                Log.warn("desktop layer: a surface window could not be closed (" + why + "): " + Log.describe(t));
            }
        }
        LIVE_SURFACES.clear();
        return closed;
    }

    /**
     * Fits the live surfaces to the display now, in this frame.
     *
     * <p>The only fit used to be the 400 ms tick, so a theme change left the dock surface at the previous theme's size
     * until the next tick - a full-second window after the click in the measured run. A theme can change the height of
     * the dock band, so the fit is run once immediately after the theme is applied instead of being waited for.
     */
    public static boolean fitNow() {
        DesktopGeometry.Frame now;
        try {
            now = DesktopGeometry.frame(displays());
        } catch (Throwable t) {
            Log.warn("desktop layer: the display could not be measured for an immediate fit: " + Log.describe(t));
            return false;
        }
        if (now == null) return false;
        int fitted = 0;
        for (Surface s : LIVE_SURFACES) {
            try {
                if (s.stage == null || !s.stage.isShowing()) continue;
                s.resizeScene(now);
                s.fitToDockAndWidgets(now);
                fitted++;
            } catch (Throwable t) {
                Log.warn("desktop layer: a surface could not be fitted straight after the theme change: "
                        + Log.describe(t));
            }
        }
        if (fitted > 0) Log.info("desktop layer: " + fitted + " surface(s) fitted to the display in the same frame as"
                + " the theme change, so the dock is not left at the previous theme's size");
        return fitted > 0;
    }

    /**
     * Applies a desktop theme to the layer that is already up, without closing a window.
     *
     * <p>Changing the desktop theme used to close the layer and open a new one. On a Windows run that cost the whole
     * desktop: the close detached the background from Explorer, and the layer that replaced it could not find its own
     * window again, so ten seconds later the log said "the window never appeared, so nothing was attached" and the
     * desktop had no themed background at all. The wallpaper write happens on the same path, which is why it looked
     * intermittent: any theme change that also wrote a wallpaper started the cycle. The three experiences already draw
     * everything from the theme, so the theme is simply given to them.
     *
     * @return whether a running layer was found and given the theme
     */
    public static boolean retheme(AppContext ctx) {
        DesktopThemeSpec spec = themeFor(ctx);
        int done = 0;
        for (DesktopExperience e : LIVE) {
            try {
                e.setTheme(spec);
                done++;
            } catch (Throwable t) {
                Log.error("desktop layer: the running layer could not take the new theme", t);
            }
        }
        if (done == 0) {
            Log.info("desktop layer: no running layer to re-theme");
            return false;
        }
        Log.info("desktop layer: theme " + (spec == null ? "none" : spec.key() + " (" + spec.nameEn + ")")
                + " applied to the running layer in place, " + done + " surface(s); no window was closed");
        // The new theme can carry a different dock band height, and the fit used to be the 400 ms tick's job alone.
        fitNow();
        return true;
    }

    /** Opens the layer on the primary display and attaches it to the desktop. Returns the stage for shutdown. */
    public static Stage open(AppContext ctx, Shell shell) {
        // One layer per machine: a second instance would put a second window in the same place and fight the first.
        java.nio.file.Path pidFile = com.dsx.core.AppPaths.root().resolve("desktop-layer.pid");
        try {
            if (java.nio.file.Files.exists(pidFile)) {
                String previous = java.nio.file.Files.readString(pidFile).trim();
                long pid = Long.parseLong(previous);
                if (pid != ProcessHandle.current().pid() && LayerProcess.running(pid)) {
                    // A live pid is not proof of a live layer: a killed run leaves the file behind, the number is
                    // reused by something else on the machine, and every later start then refuses to open a desktop
                    // for as long as that other process lives - the dock and the widgets simply never appear, with
                    // one line in the log. The window is the thing that decides.
                    if (User32.INSTANCE.FindWindow(null, TITLE) != null) {
                        Log.warn("desktop layer already running as process " + pid + "; not starting a second one");
                        return null;
                    }
                    Log.warn("desktop layer: the single-instance file names process " + pid
                            + ", which is alive but has no layer window, so that claim is stale and the layer starts");
                }
            }
            java.nio.file.Files.writeString(pidFile, String.valueOf(ProcessHandle.current().pid()));
        } catch (Exception e) {
            Log.warn("desktop layer: could not read or write the single-instance file: " + Log.describe(e));
        }
        if (User32.INSTANCE.FindWindow(null, TITLE) != null) {
            // A second layer window would fight the first for the same desktop, and closing one of them reads as the layer
            // vanishing. There is exactly one.
            Log.warn("desktop layer: a layer window already exists, so no second one is made");
            return null;
        }
        // A surface on the screen is the layer, so a second one is not built on top of it. The old guard looked for the
        // background window, which is hidden on every Windows start, so it never fired and each desktop change built
        // another dock window over the one that was already there.
        if (up()) {
            Log.info("desktop layer: a surface is already on the screen, so no second layer is made");
            return null;
        }
        // Nothing of this process is on the screen, so anything still in the surface list is a window left over from an
        // earlier layer. It is closed here, so a session cannot accumulate dock windows.
        int stale = closeSurfaces("left over from an earlier layer");
        if (stale > 0) Log.info("desktop layer: " + stale + " surface window(s) left over from an earlier layer were"
                + " closed before this one, so a session cannot accumulate dock windows");
        Stage stage = new Stage(StageStyle.UNDECORATED);
        stage.setTitle(TITLE);
        LIVE.clear();
        DesktopExperience experience = new DesktopExperience(ctx, shell);
        experience.setTheme(themeFor(ctx));
        LIVE.add(experience);
        StackPane root = new StackPane(experience);
        javafx.geometry.Rectangle2D bounds = Screen.getPrimary().getVisualBounds();
        Scene scene = new Scene(root, bounds.getWidth(), bounds.getHeight());
        stage.setScene(scene);
        stage.setX(bounds.getMinX());
        stage.setY(bounds.getMinY());

        stage.show();
        // The background layer is a surface on the desktop too, so it stays off the taskbar and out of Alt-Tab, the
        // same way the dock surface and every widget does.
        Log.info("desktop layer: " + TITLE + " taskbar presence "
                + (com.dsx.desktop.WindowPresence.hideFromTaskbar(TITLE) ? "none"
                   : "still a normal window (" + com.dsx.desktop.WindowPresence.why() + ")"));

        // The dock and the widgets cannot be clicked inside a click-through background, and on Windows that background
        // also sits behind the icon host. They get their own window at desktop level: it takes a click only where the
        // dock or a widget actually draws, and every other click falls through to the desktop. Same theme, same
        // renderer, one instance per surface because a node cannot live in two windows.
        // Above-other-windows is off unless it is asked for now. The older builds read this from keys that a profile
        // written by them still carries as true, and those keys were also shared with the overlay strip, so an owner
        // who never asked for a desktop over his programs kept getting one after every update. The new keys start
        // false for everybody, and the old ones are left in the file untouched in case something else reads them.
        final boolean dockAbove = ctx.settings.getBool("desktop.dock.aboveWindows.v2", false);
        final boolean widgetsAbove = ctx.settings.getBool("desktop.widgets.aboveWindows.v2", false);
        if (ctx.settings.getBool("desktop.dock.aboveWindows", false)
                || ctx.settings.getBool("desktop.widgets.aboveWindows", false)
                || ctx.settings.getBool("desktop.overlay.aboveWindows", false)) {
            com.dsx.core.Log.info("desktop layer: this profile carries an old above-other-windows setting; the surfaces"
                    + " stay at desktop level until the person asks for them to be raised (dock "
                    + dockAbove + ", widgets " + widgetsAbove + ")");
        }
        // One window carries the dock and the widgets on Windows. The second window failed in five different ways
        // across six builds - never made, made late, made as a stub, made with no line, and made only for the layer to
        // detach afterwards - and each fix moved the failure rather than removing it. A node cannot live in two
        // windows, but it does not have to: the dock and the widget cards are drawn by the same DesktopExperience, so
        // one surface draws both and there is no second surface to lose. OVERLAY_ONLY is exactly that: no wallpaper,
        // the widget composition and the dock.
        Surface dockSurface = overlaySurface(ctx, shell, bounds, DesktopExperience.Surface.OVERLAY_ONLY, DOCK_TITLE);
        Surface widgetSurface = dockSurface;
        LIVE_SURFACES.add(dockSurface);
        if (widgetSurface != dockSurface) LIVE_SURFACES.add(widgetSurface);
        // The background instance keeps only its half.
        experience.setSurface(DesktopExperience.Surface.BACKGROUND_ONLY);
        Log.info("desktop layer: one surface carries the dock and the widgets on Windows, and it is "
                + (dockSurface.stage.isShowing() ? "showing" : "NOT showing") + " as \"" + DOCK_TITLE + "\"");
        Log.info("desktop layer: the dock and the widgets share it, "
                + (dockAbove || widgetsAbove ? "above ordinary windows" : "at desktop level"));
        // The dock and the widget surfaces are separate windows, so hiding the background must not take them with it.
        // It did: when the background could not be attached it hid itself, and this handler closed both surfaces in the
        // same moment, so the log said they were on their own surfaces and the machine had no dock and no widgets. The
        // flag is set only by that one branch.
        final boolean[] backgroundOnly = {false};
        stage.addEventHandler(javafx.stage.WindowEvent.WINDOW_HIDING, ev ->
                Log.info("desktop layer: the background window is being hidden"
                        + (backgroundOnly[0] ? " by the attach path, the surfaces stay up" : " and it is not the attach path")));
        stage.addEventHandler(javafx.stage.WindowEvent.WINDOW_HIDDEN, ev -> {
            com.dsx.desktop.DockBand.clear();
            if (backgroundOnly[0]) {
                Log.info("desktop layer: the background is hidden and the dock and widget surfaces are left up");
                return;
            }
            dockSurface.stage.close();
            if (widgetSurface != dockSurface) widgetSurface.stage.close();
        });
        // One tick follows the displays and keeps both surfaces fitted. A display added or removed, a resolution change
        // and a scale change all land here: the layer moves and resizes to the primary display, the scenes inside the
        // surfaces take the new size, and each surface is re-fitted to what it draws. A scale change is caught even when
        // the rectangle stays the same, which is exactly what a 100% to 200% change looks like.
        final DesktopGeometry.Frame[] lastFrame = {null};
        final Runnable follow = () -> {
            DesktopGeometry.Frame now = DesktopGeometry.frame(displays());
            if (now != null && DesktopGeometry.changed(lastFrame[0], now)) {
                Log.info(DesktopGeometry.changeLine(lastFrame[0], now));
                stage.setX(now.x);
                stage.setY(now.y);
                stage.setWidth(now.width);
                stage.setHeight(now.height);
                dockSurface.resizeScene(now);
                widgetSurface.resizeScene(now);
                lastFrame[0] = now;
            }
            DesktopGeometry.Frame f = lastFrame[0];
            if (f == null) return;
            dockSurface.fitToDockAndWidgets(f);
            dockSurface.placeIfMissing(dockAbove || widgetsAbove);
        };
        final javafx.animation.Timeline fitting = new javafx.animation.Timeline(
                new javafx.animation.KeyFrame(javafx.util.Duration.millis(400), ev -> follow.run()));
        fitting.setCycleCount(javafx.animation.Animation.INDEFINITE);
        fitting.play();
        // The screen list only fires when a display appears or goes away; the tick catches scale and resolution changes.
        final javafx.collections.ListChangeListener<javafx.stage.Screen> screens = c -> follow.run();
        Screen.getScreens().addListener(screens);
        Platform.runLater(() -> Platform.runLater(() -> {
            follow.run();
            Log.info("desktop layer: " + dockSurface.applied + " for the dock; " + widgetSurface.applied
                    + " for the widgets");
        }));
        stage.addEventHandler(javafx.stage.WindowEvent.WINDOW_HIDDEN, ev -> {
            fitting.stop();
            Screen.getScreens().removeListener(screens);
        });

        String surfaceShots = com.dsx.core.BuildFlags.testProperty("dsx.captureSurfaces", "");
        if (!surfaceShots.isBlank()) {
            javafx.animation.PauseTransition wait = new javafx.animation.PauseTransition(javafx.util.Duration.seconds(7));
            wait.setOnFinished(e -> {
                dockSurface.snapshotTo(surfaceShots + "-dock-and-widgets.png");
            });
            wait.play();
        }

        String shot = com.dsx.core.BuildFlags.testProperty("dsx.captureLayer", "");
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
        // The window has to exist before it can be found. It used to re-post itself with Platform.runLater, forty times
        // with no gap, which put forty tasks in front of every real event on the FX thread - a close among them, which
        // is why closing the window took seconds to take effect. Each try now waits 100 ms on a timer, so the thread is
        // free between tries and an event posted at any moment is handled at once.
        final int[] tries = {0};
        Runnable find = new Runnable() {
            @Override
            public void run() {
                HWND hwnd = User32.INSTANCE.FindWindow(null, TITLE);
                if (hwnd == null && ++tries[0] < 50) {
                    javafx.animation.PauseTransition later = new javafx.animation.PauseTransition(
                            javafx.util.Duration.millis(100));
                    later.setOnFinished(ev -> run());
                    later.play();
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
                else {
                    // The themed background is the real desktop wallpaper now, so this window has nothing to draw: it
                    // is hidden rather than left as an undecorated full-screen window over the buyer's desktop. The dock
                    // and the widgets are separate windows and are unaffected.
                    Log.info("desktop layer: no background window; " + r.message
                            + ". The desktop background itself: " + com.dsx.desktop.WallpaperService.lastOutcome());
                    backgroundOnly[0] = true;
                    stage.hide();
                }
                // The dock surface is an ordinary window, not part of the desktop background, so it is placed in the
                // window order rather than attached: desktop level by default, above other windows when asked for.
                if (DesktopLayer.available()) {
                    // One window now carries the dock and the widgets, so there is one handle to find and one level
                    // to set. The lookup waits for the window instead of reading it once: a handle exists only after
                    // the toolkit has made it, and a single read at this moment found neither surface in an earlier run.
                    LayerPlacement.Level level = LayerPlacement.levelFor(dockAbove || widgetsAbove, false);
                    long iconHost = DesktopLayer.iconHostHandle();
                    long dock = dockSurface.handle != 0 ? dockSurface.handle : handleWhenThere(DOCK_TITLE, 20);
                    if (dock != 0) {
                        DesktopLayer.placeSurface(dock, level == LayerPlacement.Level.ABOVE_WINDOWS);
                        dockSurface.placed = true;
                        widgetSurface.placed = true;
                        Log.info("desktop layer: one surface holds the dock and the widgets, placed at 0x"
                                + Long.toHexString(dock));
                        dockSurface.logOnScreen("after placement");
                    } else {
                        Log.warn("desktop layer: the dock and widget surface window was not found yet; the tick will"
                                + " place it when it appears");
                    }
                    Log.info(LayerPlacement.describe(level, level, iconHost));
                }
                // Explorer restarting takes the layer with it; notice and put the layer back rather than vanishing.
                // Only while something was attached: an unattached window has nothing to watch for.
                javafx.animation.Timeline watch = r.ok ? new javafx.animation.Timeline(
                        new javafx.animation.KeyFrame(javafx.util.Duration.seconds(5), ev -> {
                            if (!DesktopLayer.isAttached(handle)) {
                                DesktopLayer.Result again = DesktopLayer.attach(handle);
                                if (again.ok) {
                                    Log.info("desktop layer: re-attached after losing the background layer: " + again.message);
                                } else {
                                    Log.error("desktop layer: lost the background layer and could not re-attach: " + again.message);
                                }
                            }
                        })) : null;
                if (watch != null) {
                    watch.setCycleCount(javafx.animation.Animation.INDEFINITE);
                    watch.play();
                    stage.addEventHandler(javafx.stage.WindowEvent.WINDOW_HIDDEN, ev -> watch.stop());
                }
            }
        };
        Platform.runLater(find);
        stage.setOnCloseRequest(e -> {
            // Named, with a stack, the moment it happens: on .56 the layer was placed and then destroyed in the same
            // second with no shutdown in the log, so something is closing this stage and inference was not finding it.
            Log.error("desktop layer: the layer window was asked to close; this is the caller", new Throwable("layer close"));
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
        // The holder starts empty and the window is shown before anything is built into it. Building the cards first
        // meant a theme whose cards could not be built took the window with it: the surface was never shown, nothing
        // said why, and on that theme the desktop had no widgets at all. Now the window exists first, its content is
        // built after it, and a failure is named in the log instead of being silence.
        StackPane holder = new StackPane();
        holder.setMinSize(bounds.getWidth(), bounds.getHeight());
        holder.setPrefSize(bounds.getWidth(), bounds.getHeight());
        holder.setMaxSize(bounds.getWidth(), bounds.getHeight());
        holder.setPickOnBounds(false);
        StackPane root = new StackPane(holder);
        StackPane.setAlignment(holder, javafx.geometry.Pos.TOP_LEFT);
        root.setPickOnBounds(false);
        // Modena, the stock JavaFX stylesheet, paints the scene root #F4F4F4 - a light grey - no matter what the scene
        // fill is. A transparent stage over that is a solid grey panel across the whole window, which is exactly what a
        // measured 244,244,244 over the desktop was. The root is given its own transparent background so the default
        // stops showing through; the holder and the cards keep whatever they already paint.
        root.setStyle("-fx-background-color: transparent;");
        // The root may not claim a minimum size, or the window could never be fitted smaller than the whole desktop.
        root.setMinSize(0, 0);
        Scene scene = new Scene(root, bounds.getWidth(), bounds.getHeight());
        scene.setFill(javafx.scene.paint.Color.TRANSPARENT);
        s.setScene(scene);
        s.setX(bounds.getMinX());
        s.setY(bounds.getMinY());
        // The size is set before the show, not left to the scene: a window that is shown before it has a size can be
        // made with no size at all on Windows, and a window with no size is in no enumeration and cannot be found by
        // its title afterwards.
        s.setWidth(bounds.getWidth());
        s.setHeight(bounds.getHeight());
        // The content is built BEFORE the window is shown, so the first fit measures real cards and the dock band
        // rather than an empty holder. Showing first and building after was a regression: the fit ran against nothing
        // and sized the surface to a stub at the top-left corner (a 282x173 window for theme 89 where the layer computed
        // 1070x376 at 14,188). A build that throws still leaves a window, because the throw is caught here and the
        // window is shown anyway with the failure named in the log.
        DesktopExperience built = null;
        try {
            built = new DesktopExperience(ctx, shell);
            built.setTheme(themeFor(ctx));
            built.setSurface(surface);
            built.setPickOnBounds(false);
            holder.getChildren().add(built);
            LIVE.add(built);
            Log.info("desktop layer: " + title + " content built before the window is shown, "
                    + built.widgetNodes().size() + " widget card(s)");
        } catch (Throwable t) {
            Log.error("desktop layer: the content of " + title + " could not be built, so that window is shown empty"
                    + " and this is the failure that left it that way", t);
        }
        s.show();
        // The dock and the widgets are one surface on the desktop, and the desktop is not an application: it is kept
        // off the taskbar for the same reason a widget is. Same call, same answer in the log.
        Log.info("desktop layer: " + title + " taskbar presence "
                + (com.dsx.desktop.WindowPresence.hideFromTaskbar(title) ? "none"
                   : "still a normal window (" + com.dsx.desktop.WindowPresence.why() + ")"));
        Surface made = new Surface(s, built, holder);
        made.title = title;
        // This line is written before anything that can fail. It used to carry the native window handle, so a failed
        // lookup lost the line while the window itself was there: on .51 one theme had a widget window at 1, 3 and 6
        // seconds and no "shown" line at all, and the log read as if the surface had never been made. Two lines now:
        // this one only says the window was shown, and the handle is looked up after it, in its own guard.
        Log.info("desktop layer: " + title + " shown, " + (int) s.getWidth() + "x" + (int) s.getHeight());
        try {
            // Waited for rather than read once, and kept on the surface: every later placement uses this handle, so the
            // window is never looked up by its title again after the one moment it was created.
            made.handle = handleWhenThere(title, 40);
            Log.info("desktop layer: " + title + " native window "
                    + (made.handle != 0 ? "0x" + Long.toHexString(made.handle) : "not there yet after 2 s"));
        } catch (Throwable t) {
            Log.warn("desktop layer: " + title + " is shown, but looking up its native window failed: " + Log.describe(t));
        }
        // A TRANSPARENT stage is only see-through where the session composites windows. Where it does not, the window
        // paints the system's window colour across everything it covers - a solid panel over the desktop - so the same
        // colour is keyed out of the window instead and only the dock band and the cards remain.
        boolean dwm = DesktopLayer.dwmComposition();
        Log.info("desktop layer: " + title + " transparency: the session "
                + (dwm ? "composites windows, so the transparent stage is enough" : "does NOT composite windows, so the"
                + " window is made see-through by colour key"));
        if (!dwm && made.handle != 0) {
            root.setStyle("-fx-background-color: " + TRANSPARENT_KEY_CSS + ";");
            holder.setStyle("-fx-background-color: " + TRANSPARENT_KEY_CSS + ";");
            DesktopLayer.keyOutColour(made.handle, TRANSPARENT_KEY_RGB);
        }
        return made;
    }

    /** The displays as the toolkit reports them: usable rectangle, scale, and which one Windows calls primary. */
    private static java.util.List<DesktopGeometry.Display> displays() {
        java.util.List<DesktopGeometry.Display> out = new java.util.ArrayList<>();
        javafx.stage.Screen primary = Screen.getPrimary();
        for (javafx.stage.Screen s : Screen.getScreens()) {
            javafx.geometry.Rectangle2D b = s.getVisualBounds();
            out.add(new DesktopGeometry.Display(b.getMinX(), b.getMinY(), b.getWidth(), b.getHeight(),
                    s.getOutputScaleX(), s.equals(primary)));
        }
        return out;
    }

    /** The window handle of one of our surfaces, or 0 when the window is not there. */
    private static long handleOf(String title) {
        HWND h = User32.INSTANCE.FindWindow(null, title);
        return h == null ? 0 : com.sun.jna.Pointer.nativeValue(h.getPointer());
    }

    /**
     * Waits for one of our surface windows to exist, and says what it found. A toolkit window is made on the FX thread
     * a moment after the stage is shown, so a lookup taken straight afterwards can miss a window that is about to be
     * there; this waits up to the given number of 50 ms steps and reports the wait in the log either way.
     */
    private static long handleWhenThere(String title, int steps) {
        for (int i = 0; i < steps; i++) {
            long h = handleOf(title);
            if (h != 0) {
                if (i > 0) Log.info("desktop layer: the window titled " + title + " was found after " + (i * 50) + " ms");
                return h;
            }
            try {
                Thread.sleep(50);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            }
        }
        Log.warn("desktop layer: no window titled " + title + " appeared within " + (steps * 50) + " ms");
        return 0;
    }

    /** One of our surface windows, with the scene that shows the whole desktop through it. */
    private static final class Surface {
        final Stage stage;
        /** The content, built once the window is up. Null while the window is up and its content is not. */
        DesktopExperience exp;
        final StackPane holder;
        SurfaceFit applied = SurfaceFit.none();
        /** True while the window is hidden because no widget card was visible, so that is said once, not every tick. */
        private boolean hiddenForNoCards;
        /** The window title this surface is known by, so a window that appears late can still be found and placed. */
        String title = "";
        /** Whether the window order has been applied to this surface's window. */
        boolean placed;
        /**
         * The native handle found while the window was being created. It is kept so nothing has to look the window up by
         * its title a second time: on a Windows run the later lookup missed a window that existed, and a handle already
         * in hand cannot miss.
         */
        long handle;

        /**
         * Places this surface's window if it was not there when the layer started, and says so once.
         *
         * <p>A toolkit window is made a moment after its stage is shown, and on a busy machine that moment can fall
         * outside the wait the start does. The surface used to be left unplaced for the rest of the run with one warning
         * in the log, which read as the widget surface never existing at all. This runs on the same tick that fits the
         * surfaces, so a window that appears late is still placed, and the line says it happened.
         */
        /** How many ticks have found no native window for this surface, so a surface that never got one is shown again. */
        private int misses;
        /** Whether the surface has already been shown a second time, so that happens once and not every two seconds. */
        private boolean reshown;

        void placeIfMissing(boolean aboveWindows) {
            if (placed) return;
            // Counted before the lookup, so a lookup that throws still advances it: on .54 the retry never fired on the
            // theme with no widget window, and a throw on every tick would look exactly like that from the log.
            misses++;
            long h;
            try {
                // The handle taken at creation is used first; the title lookup is only the fallback for a window that
                // did not exist then.
                h = handle != 0 ? handle : handleOf(title);
            } catch (Throwable t) {
                // A throw here would end the tick that fits the surfaces, so the guard is not decoration.
                Log.warn("desktop layer: looking up " + title + " to place it failed: " + Log.describe(t));
                return;
            }
            if (h == 0) {
                // A stage that has been shown but has no window of its own: the toolkit did not make one. On the
                // runner's .51 logs that is exactly what two of the three themes showed - the surface was fitted to a
                // rectangle and no window of that name existed in the process. Showing it again is the one thing the
                // application can do about it, and it is said in the log either way, so the next run answers whether a
                // second show makes the window or whether the toolkit refuses it on those themes.
                if (misses >= 5 && !reshown) {
                    reshown = true;
                    Log.warn("desktop layer: " + title + " has no native window after " + (misses * 400)
                            + " ms of ticks, so it is hidden and shown again");
                    try {
                        stage.hide();
                        stage.show();
                        Log.info("desktop layer: " + title + " shown again, showing=" + stage.isShowing());
                    } catch (Throwable t) {
                        Log.error("desktop layer: " + title + " could not be shown again", t);
                    }
                }
                return;
            }
            DesktopLayer.placeSurface(h, aboveWindows);
            placed = true;
            Log.info("desktop layer: " + title + " appeared late and was placed (0x" + Long.toHexString(h) + ")");
        }

        Surface(Stage stage, DesktopExperience exp, StackPane holder) {
            this.stage = stage;
            this.exp = exp;
            this.holder = holder;
        }

        /** Takes the new desktop size: the scene inside keeps that size whatever the window shows of it. */
        void resizeScene(DesktopGeometry.Frame frame) {
            holder.setMinSize(frame.width, frame.height);
            holder.setPrefSize(frame.width, frame.height);
            holder.setMaxSize(frame.width, frame.height);
            applied = SurfaceFit.none();
        }

        /** Fits the window to the dock band: the dock takes a click, and every other click reaches the desktop. */
        void fitToDock(DesktopGeometry.Frame frame) {
            if (exp == null) return;
            apply(SurfaceFit.fit(rectOf(exp.dockNode()), frame.width, frame.height,
                    DesktopGeometry.scaled(6, frame.scale)), frame);
        }

        /**
         * Fits the window to the dock band and the widget cards together, which is what the one surface carries. The
         * union is never empty while the dock draws, so this surface cannot be hidden for having nothing in it.
         */
        void fitToDockAndWidgets(DesktopGeometry.Frame frame) {
            if (exp == null) return;
            if (exp.widgetDragActive()) {
                showAgain();
                apply(SurfaceFit.full(frame.width, frame.height), frame);
                return;
            }
            java.util.List<double[]> rects = new java.util.ArrayList<>();
            try {
                rects.add(rectOf(exp.dockNode()));
            } catch (Throwable t) {
                Log.warn("desktop layer: the dock band could not be measured: " + Log.describe(t));
            }
            for (javafx.scene.Node n : exp.widgetNodes()) {
                if (n.getScene() == null || !n.isVisible()) continue;
                rects.add(rectOf(n));
            }
            double[] all = SurfaceFit.union(rects);
            if (all == null) {
                Log.warn("desktop layer: neither the dock nor a widget card could be measured, so the surface is left"
                        + " at its current size");
                return;
            }
            showAgain();
            apply(SurfaceFit.fit(all, frame.width, frame.height, DesktopGeometry.scaled(16, frame.scale)), frame);
        }

        /** Fits the window to the widget cards. While one is dragged the window takes the screen, so it can travel. */
        void fitToWidgets(DesktopGeometry.Frame frame) {
            if (exp == null) return;
            if (exp.widgetDragActive()) {
                showAgain();
                apply(SurfaceFit.full(frame.width, frame.height), frame);
                return;
            }
            java.util.List<double[]> rects = new java.util.ArrayList<>();
            for (javafx.scene.Node n : exp.widgetNodes()) {
                if (n.getScene() == null || !n.isVisible()) continue;
                rects.add(rectOf(n));
            }
            double[] cards = SurfaceFit.union(rects);
            if (cards == null) {
                // No card to show. This used to resize the window to nothing, and a window with no size is in no window
                // enumeration and leaves no line anywhere: it read as the widget surface disappearing on its own. It is
                // hidden on purpose instead, said once, and it comes back by itself on the next fit that has a card in
                // it, so a machine that loses its cards for a moment gets them back without a restart.
                if (stage.isShowing()) {
                    stage.hide();
                    Log.info("no widget card is visible, so the widget surface is hidden");
                }
                hiddenForNoCards = true;
                applied = SurfaceFit.none();
                return;
            }
            showAgain();
            apply(SurfaceFit.fit(cards, frame.width, frame.height,
                    DesktopGeometry.scaled(16, frame.scale)), frame);
        }

        /** Brings the window back after a fit that had no cards in it, and says so once. */
        private void showAgain() {
            if (!hiddenForNoCards) return;
            hiddenForNoCards = false;
            if (!stage.isShowing()) {
                stage.show();
                Log.info("a widget card is visible again, so the widget surface is shown");
            }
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
                // The scene keeps the size of the whole desktop and the window shows its top-left corner, which the
                // holder's translate has already moved the dock or the cards into. So the window's own size is the
                // crop of the snapshot, and what comes out is what a person sees through that window.
                javafx.scene.image.WritableImage whole = stage.getScene().snapshot(null);
                // The window shows the scene from its own top-left corner, so the window's size is the crop.
                int w = (int) Math.min(applied.width, whole.getWidth());
                int h = (int) Math.min(applied.height, whole.getHeight());
                javafx.scene.image.WritableImage img = whole;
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

        private void apply(SurfaceFit f, DesktopGeometry.Frame frame) {
            if (f.sameAs(applied)) return;
            applied = f;
            holder.setTranslateX(-f.x);
            holder.setTranslateY(-f.y);
            if (Math.abs(stage.getWidth() - f.width) >= 1) stage.setWidth(f.width);
            if (Math.abs(stage.getHeight() - f.height) >= 1) stage.setHeight(f.height);
            double wx = frame.x + f.x, wy = frame.y + f.y;
            if (Math.abs(stage.getX() - wx) >= 1) stage.setX(wx);
            if (Math.abs(stage.getY() - wy) >= 1) stage.setY(wy);
            logOnScreen("after a fit");
        }

        /**
         * Says where the window really is, as the shell reports it, beside where it was asked to be. The toolkit's own
         * numbers are kept in the same line rather than dropped: a gap between the two is the useful part, and it is
         * what a later reader needs to see instead of one number that only looked authoritative.
         */
        void logOnScreen(String why) {
            long h = handle != 0 ? handle : handleWhenThere(title, 2);
            int[] m = DesktopLayer.measure(h);
            if (m == null) {
                Log.info("desktop layer: " + title + " on screen: the shell did not report its rectangle (" + why + ")");
                return;
            }
            Log.info("desktop layer: " + title + " on screen " + m[2] + "x" + m[3] + " at " + m[0] + "," + m[1]
                    + " (" + why + "; asked for " + applied + ")");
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
