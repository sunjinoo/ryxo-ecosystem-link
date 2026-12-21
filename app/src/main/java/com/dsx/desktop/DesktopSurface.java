package com.dsx.desktop;

import com.dsx.core.Log;
import com.dsx.i18n.T;
import com.dsx.metrics.Snapshot;
import com.dsx.ui.AppContext;
import com.dsx.ui.Shell;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.util.Duration;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;

/**
 * The desktop surface: the wallpaper layer, the icon column, the widget layer, the taskbar and the lock screen.
 *
 * This is the surface a desktop theme restyles - the theme engine writes the taskbar, clock, icon shapes, folder
 * and lock-screen rules for it. Every number on it comes from the same live sampler as the dashboard, and a
 * value the operating system does not expose is shown as not available rather than as a plausible figure.
 */
public final class DesktopSurface extends StackPane {

    private static final DateTimeFormatter CLOCK = DateTimeFormatter.ofPattern("HH:mm");
    // The date under the lock screen is formatted in the interface's own language: a pattern is not a row, it is an
    // order - day name, day, month - and that order is not the same in Arabic or Chinese. See com.dsx.i18n.Dates.
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("EEE d MMMM");

    private final AppContext ctx;
    private final Shell shell;
    private final StackPane wallpaperLayer = new StackPane();
    private String screenWallpaper = "";
    /** How the icons are arranged: one column, two, or three. Chosen per screen on the Screens page. */
    private final javafx.scene.layout.FlowPane iconLayer =
            new javafx.scene.layout.FlowPane(javafx.geometry.Orientation.VERTICAL, 12, 12);
    private String iconLayout = "stack";
    private final FlowPane widgetLayer = new FlowPane(14, 14);
    private final HBox taskbar = new HBox(8);
    private final StackPane lockLayer = new StackPane();
    private final Label clockLabel = new Label();
    private final Label tileClock = new Label();
    private final Label lockClock = new Label();
    private final Label lockDate = new Label();
    private final Label cpuTile = new Label();
    private final Label memoryTile = new Label();
    private final Label networkTile = new Label();
    private final Label storageTile = new Label();
    private final Label uptimeTile = new Label();
    /** The Start menu this surface's taskbar opens; built on first use so a page that is never opened costs nothing. */
    private StartMenu startMenu;
    private Button startButton;
    /** Held so the capture animations are not collected before they run. */
    private Timeline captureOpen;
    private Timeline captureGrab;

    public DesktopSurface(AppContext ctx, Shell shell) {
        this.ctx = ctx;
        this.shell = shell;
        getStyleClass().add("desktop-surface");

        wallpaperLayer.getStyleClass().add("desktop-wallpaper");
        wallpaperLayer.setMinHeight(240);

        iconLayer.getStyleClass().add("desktop-icons");
        iconLayer.setPadding(new Insets(18));
        iconLayer.getChildren().addAll(
                icon("\u25A3", "Dashboard", "dashboard"),
                icon("\u25D0", "Themes", "themes"),
                icon("\u25C8", "Skins", "skins"),
                icon("\u25A4", "Desktop", "desktop"),
                icon("\u25CE", "Lisa", "assistant"),
                icon("\u25A6", "System", "system"));

        widgetLayer.getStyleClass().add("desktop-widgets");
        widgetLayer.setPadding(new Insets(18));
        widgetLayer.setAlignment(Pos.TOP_LEFT);
        widgetLayer.setPrefWrapLength(700);
        widgetLayer.getChildren().addAll(
                tile(tileClock, "CLOCK", 200, 96),
                tile(cpuTile, "CPU", 180, 96),
                tile(memoryTile, "MEMORY", 200, 96),
                tile(networkTile, "NETWORK", 220, 96),
                tile(storageTile, "STORAGE", 200, 96),
                tile(uptimeTile, "UPTIME", 200, 96));

        buildTaskbar();
        // a capture run opens the Start menu on its own, because a popup is its own window and a click cannot be
        // scripted into a snapshot of the main window
        if (com.dsx.core.BuildFlags.testProperty("dsx.startMenuCapture", null) != null) {
            Log.info("start menu capture armed: " + com.dsx.core.BuildFlags.testProperty("dsx.startMenuCapture", null));
            captureOpen = new Timeline(new KeyFrame(Duration.seconds(3), e -> {
                if (startButton != null) startButton.fire();
            }));
            captureOpen.play();
            // the menu is its own window, so the proof is a snapshot of the menu itself, taken after it is open
            captureGrab = new Timeline(new KeyFrame(Duration.seconds(6), e -> {
                if (startMenu != null) {
                    boolean ok = startMenu.captureTo(java.nio.file.Path.of(com.dsx.core.BuildFlags.testProperty("dsx.startMenuCapture", null)));
                    Log.info("start menu capture " + (ok ? "written to " : "failed for ") + com.dsx.core.BuildFlags.testProperty("dsx.startMenuCapture", null));
                }
            }));
            captureGrab.play();
        }

        BorderPane inner = new BorderPane();
        inner.getStyleClass().add("desktop-layer");
        inner.setLeft(iconLayer);
        applyIconLayout();
        inner.setCenter(widgetLayer);
        inner.setBottom(taskbar);

        buildLockLayer();

        getChildren().addAll(wallpaperLayer, inner, lockLayer);
        setPrefHeight(430);
        setMinHeight(360);

        applyWallpaper();

        Timeline tick = new Timeline(new KeyFrame(Duration.seconds(1), e -> tickClock()));
        tick.setCycleCount(Timeline.INDEFINITE);
        tick.play();
        tickClock();

        if (com.dsx.core.BuildFlags.testProperty("dsx.lock", null) != null) Platform.runLater(this::lock);

        ctx.metrics.addListener(s -> Platform.runLater(() -> render(s)));
        Snapshot latest = ctx.metrics.latest();
        if (latest != null) render(latest);
    }

    // ------------------------------------------------------------------ layers

    private VBox icon(String glyph, String name, String viewId) {
        Label mark = new Label(glyph);
        mark.getStyleClass().add("desktop-icon-glyph");
        Label text = new Label(T.t(name));
        text.getStyleClass().add("desktop-icon-label");
        VBox box = new VBox(6, mark, text);
        box.getStyleClass().add("desktop-icon");
        box.setAlignment(Pos.CENTER);
        box.setPrefWidth(84);
        box.setOnMouseClicked(e -> {
            // Its own window, the way a real desktop opens an application, not a page inside this one.
            if (shell != null) shell.openInWindow(viewId);
        });
        return box;
    }

    private VBox tile(Label value, String captionKey, double width, double height) {
        Label caption = new Label(T.t(captionKey));
        caption.getStyleClass().add("desktop-widget-caption");
        value.getStyleClass().add("desktop-widget-value");
        VBox box = new VBox(6, caption, value);
        box.getStyleClass().add("desktop-widget");
        box.setPrefSize(width, height);
        box.setPadding(new Insets(12, 14, 12, 14));
        return box;
    }

    private void buildTaskbar() {
        taskbar.getStyleClass().add("taskbar");
        taskbar.setAlignment(Pos.CENTER_LEFT);
        taskbar.setPadding(new Insets(8, 14, 8, 14));

        Button start = new Button(T.t("Start"));
        startButton = start;
        start.getStyleClass().addAll("taskbar-button", "taskbar-start");
        start.setOnAction(e -> {
            if (startMenu == null) {
                startMenu = new StartMenu(ctx,
                        view -> { if (shell != null) shell.openInWindow(view); },
                        this::lock);
            }
            startMenu.toggle(start);
        });

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        clockLabel.getStyleClass().add("taskbar-clock");

        Button lock = new Button(T.t("Lock"));
        lock.getStyleClass().add("taskbar-button");
        lock.setOnAction(e -> lock());

        taskbar.getChildren().addAll(start, spacer, clockLabel, lock);
    }

    private void buildLockLayer() {
        lockLayer.getStyleClass().add("lock-screen");
        lockLayer.setVisible(false);
        lockLayer.setManaged(false);
        lockClock.getStyleClass().add("lock-clock");
        lockDate.getStyleClass().add("lock-date");
        Button unlock = new Button(T.t("Unlock"));
        unlock.setMinWidth(javafx.scene.layout.Region.USE_PREF_SIZE);
        unlock.getStyleClass().add("lock-button");
        unlock.setOnAction(e -> unlock());
        VBox box = new VBox(8, lockClock, lockDate, unlock);
        box.setAlignment(Pos.CENTER);
        lockLayer.getChildren().add(box);
    }

    /**
     * Shows the wallpaper for the desktop: the image the user chose, or the background that came with the desktop
     * theme, or the plain gradient when neither exists. A file that is not on disk is skipped, never invented.
     */
    private void applyWallpaper() {
        wallpaperLayer.getChildren().clear();
        // a wallpaper chosen for this screen on the Screens page wins over the theme background and the desktop-wide
        // setting; a path that is no longer on disk falls through instead of leaving an empty layer
        if (!screenWallpaper.isBlank()) {
            try {
                Path chosen = Path.of(screenWallpaper);
                if (Files.isRegularFile(chosen)) {
                    showImage(chosen);
                    return;
                }
                Log.warn("the wallpaper chosen for this screen is no longer on disk: " + screenWallpaper);
            } catch (Exception e) {
                Log.warn("the wallpaper chosen for this screen could not be read: " + e.getMessage());
            }
        }
        javafx.scene.image.Image themed = themeBackgroundImage();
        if (themed != null) {
            showImage(themed);
            return;
        }
        String saved = ctx.settings.getString("desktop.wallpaper.lastPath", "");
        if (saved.isBlank()) return;
        try {
            Path p = Path.of(saved);
            if (!Files.isRegularFile(p)) {
                Log.warn("the saved wallpaper is no longer on disk: " + saved);
                return;
            }
            ImageView view = new ImageView(new Image(p.toUri().toString(), 0, 0, true, true, true));
            view.setPreserveRatio(false);
            view.setSmooth(true);
            view.fitWidthProperty().bind(wallpaperLayer.widthProperty());
            view.fitHeightProperty().bind(wallpaperLayer.heightProperty());
            wallpaperLayer.getChildren().add(view);
        } catch (Exception e) {
            Log.warn("the saved wallpaper could not be loaded: " + e.getMessage());
        }
    }

    /**
     * Which desktop theme's background belongs on the layer: the one the desktop is set to.
     *
     * <p>This used to read the app's own theme engine, which holds the desktop theme only once the Desktop page has
     * been opened. A start that went straight to the dashboard left the engine holding the app's skin, whose name has
     * no background, so the layer painted nothing and the stock wallpaper showed through. The setting is the truth;
     * the engine is the fallback for a desktop that has not chosen yet.
     */
    private String desktopThemeId() {
        String chosen = ctx.settings.getString("desktop.experience.theme", "");
        if (chosen != null && !chosen.isBlank()) return chosen;
        // Nothing chosen yet: the desktop starts on the first theme it carries, which is the one the Desktop page
        // shows as selected. An empty answer here is what left a fresh install with no background at all.
        String first = com.dsx.desktop.DesktopThemes.ALL.isEmpty() ? "" : com.dsx.desktop.DesktopThemes.ALL.get(0).key();
        if (!first.isBlank()) return first;
        return ctx.themeEngine.current() == null ? "" : ctx.themeEngine.current().id;
    }

    /**
     * The background shipped with the active desktop theme: from a folder beside the app when one is there, and from
     * inside the package otherwise. It used to be read from the folder only, which no install creates, so the layer
     * painted nothing and the stock wallpaper stayed visible behind the icons.
     */
    private javafx.scene.image.Image themeBackgroundImage() {
        try {
            String id = desktopThemeId();
            if (id == null || id.isBlank()) {
                Log.warn("the theme background: the desktop theme names no background");
                return null;
            }
            Path p = com.dsx.core.AppPaths.root().resolve("backgrounds").resolve(id + ".jpg");
            if (Files.isRegularFile(p)) {
                Log.info("the theme background: " + id + " from " + p);
                return new Image(p.toUri().toString(), 0, 0, true, true, true);
            }
            java.io.InputStream in = DesktopSurface.class.getResourceAsStream("/backgrounds/" + id + ".jpg");
            if (in == null) {
                Log.warn("the theme background: no background for " + id + " on disk or in the package");
                return null;
            }
            try (in) {
                Log.info("the theme background: " + id + " from inside the package");
                return new Image(in, 0, 0, true, true);
            }
        } catch (Exception e) {
            Log.warn("the theme background could not be loaded: " + e.getMessage());
            return null;
        }
    }

    private void showImage(Path p) {
        try {
            showImage(new Image(p.toUri().toString(), 0, 0, true, true, true));
        } catch (Exception e) {
            Log.warn("the theme background could not be loaded: " + e.getMessage());
        }
    }

    private void showImage(Image img) {
        try {
            ImageView view = new ImageView(img);
            view.setPreserveRatio(false);
            view.setSmooth(true);
            view.fitWidthProperty().bind(wallpaperLayer.widthProperty());
            view.fitHeightProperty().bind(wallpaperLayer.heightProperty());
            wallpaperLayer.getChildren().add(view);
        } catch (Exception e) {
            Log.warn("the theme background could not be shown: " + e.getMessage());
        }
    }

    // ------------------------------------------------------------------ live state

    /**
     * The icon arrangement for this screen. stack is one column, focus is one column centred, grid is two columns,
     * canvas is three. The width the icons wrap at is computed from the column count, so the arrangement is real
     * rather than a label.
     */
    public void setIconLayout(String layout) {
        this.iconLayout = layout == null || layout.isBlank() ? "stack" : layout.trim();
        applyIconLayout();
    }

    public String iconLayout() { return iconLayout; }

    private void applyIconLayout() {
        int columns;
        switch (iconLayout) {
            case "grid": columns = 2; break;
            case "canvas": columns = 3; break;
            default: columns = 1;
        }
        iconLayer.setPrefWrapLength(columns * 84.0);
        iconLayer.setAlignment("focus".equals(iconLayout) ? Pos.CENTER_LEFT : Pos.TOP_LEFT);
    }

    /** The wallpaper this screen carries, from the Screens page; blank means the theme or desktop-wide setting. */
    public void setScreenWallpaper(String path) {
        this.screenWallpaper = path == null ? "" : path.trim();
        applyWallpaper();
    }

    public void lock() {
        lockLayer.setVisible(true);
        lockLayer.setManaged(true);
        tickClock();
    }

    public void unlock() {
        lockLayer.setVisible(false);
        lockLayer.setManaged(false);
    }

    public boolean locked() { return lockLayer.isVisible(); }

    private void tickClock() {
        LocalTime now = LocalTime.now();
        clockLabel.setText(now.format(CLOCK));
        tileClock.setText(now.format(CLOCK));
        lockClock.setText(now.format(CLOCK));
        lockDate.setText(com.dsx.i18n.Dates.shortDate(LocalDate.now()));
        if (cpuTile.getText() == null || cpuTile.getText().isBlank()) cpuTile.setText(T.t("Not available"));
    }

    private void render(Snapshot s) {
        if (s == null) return;
        cpuTile.setText(s.cpuLoad < 0 ? T.t("Not available") : Math.round(s.cpuLoad) + "%");
        if (s.ramTotal > 0) {
            double used = (s.ramTotal - s.ramAvailable) / (double) s.ramTotal * 100.0;
            memoryTile.setText(Math.round(used) + "% - " + gb(s.ramAvailable) + " " + T.t("free"));
        } else {
            memoryTile.setText(T.t("Not available"));
        }
        if (s.netRxPerSec < 0 && s.netTxPerSec < 0) {
            networkTile.setText(T.t("Not available"));
        } else {
            networkTile.setText(rate(s.netRxPerSec) + " \u2193  " + rate(s.netTxPerSec) + " \u2191");
        }
        storageTile.setText(s.diskTotal > 0 ? gb(s.diskUsable) + " " + T.t("free") : T.t("Not available"));
        uptimeTile.setText(s.uptimeSec > 0 ? duration(s.uptimeSec) : T.t("Not available"));
    }

    private static String gb(long bytes) {
        return String.format("%.1f GB", bytes / (1024.0 * 1024.0 * 1024.0));
    }

    private static String rate(double bytesPerSecond) {
        if (bytesPerSecond < 0) return "0 B/s";
        if (bytesPerSecond < 1024) return Math.round(bytesPerSecond) + " B/s";
        if (bytesPerSecond < 1024 * 1024) return String.format("%.1f KB/s", bytesPerSecond / 1024.0);
        return String.format("%.1f MB/s", bytesPerSecond / (1024.0 * 1024.0));
    }

    private static String duration(long seconds) {
        long h = seconds / 3600;
        long m = (seconds % 3600) / 60;
        return h > 0 ? h + "h " + m + "m" : m + "m";
    }

    /** The real taskbar, for capture only. */
    public javafx.scene.Node taskbarNode() { return taskbar; }
}
