package com.dsx.desktop;

import com.dsx.core.AppPaths;
import com.dsx.i18n.T;
import com.dsx.metrics.Snapshot;
import com.dsx.ui.AppContext;
import com.dsx.ui.Shell;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.LinearGradient;
import javafx.scene.paint.Stop;
import javafx.util.Duration;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * The desktop experience layer: one desktop theme, built for real.
 *
 * The wallpaper, the clock, the widget set and their arrangement, the dock, the media player and its visualizer
 * all come from the theme's own specification, and every value they show is read live: the system clock, the real
 * date, the same metrics sampler the dashboard uses, a real external media session, and a real spectrum recorded
 * from the machine's own playback output. A value the system cannot supply is shown as unavailable with the reason.
 */
public final class DesktopExperience extends StackPane {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("EEE d MMMM yyyy");
    private static final DateTimeFormatter SHORT = DateTimeFormatter.ofPattern("HH:mm");

    private final AppContext ctx;
    private final Shell shell;
    private final MediaSession media;
    private final AudioSpectrum audio = new AudioSpectrum();
    private final WeatherService weather;

    private final StackPane wallpaperLayer = new StackPane();
    private ImageView wallpaperView;
    private Image wallpaperImage;
    /** The ground under the visualizer's own box, measured with the readings. Held here, not on the view, because the
     *  media card can build a fresh view after the measurement and it still lands on the same artwork. */
    private double[] spectrumGround;
    private DesktopComposition composed;
    /** How far the wallpaper is cropped in, so the visible part can slide without showing an edge. */
    private static final double WALLPAPER_CROP = 1.16;
    private final VBox composition = new VBox(14);
    /** The surface the clock reads against, sized and weighted per theme once the layout is known. */
    private StackPane clockPlate;
    private final HBox dock = new HBox(10);
    /** The same dock when it sits on the left or right edge: the same items, stacked instead of in a row. */
    private final VBox dockColumn = new VBox(10);
    /** The media tile as drawn, kept so the site gallery can capture the real element. */
    private javafx.scene.Node mediaTile;
    private final List<Runnable> liveUpdaters = new ArrayList<>();
    private final Map<String, Label> mediaLabels = new LinkedHashMap<>();
    private final Map<String, ProgressBar> mediaBars = new LinkedHashMap<>();
    private final List<Button> mediaButtons = new ArrayList<>();
    private Button mediaPlay;

    private DesktopThemeSpec spec;
    private ClockFace clock;
    private boolean clockDarkInk;
    /** True when the theme's own background is light, so ink has to go dark to stay readable. */
    private boolean lightTheme;
    private String ink;
    private String softInk;
    private String cardInk;
    private String cardSoftInk;
    /** Mean brightness of the wallpaper's middle, where the clock and most cards sit. -1 until it is measured. */
    private double wallpaperLuma = -1;
    private SpectrumView spectrum;
    private ScheduledExecutorService worker;
    /** The last time the media and spectrum sample ran, in nanoseconds, and the gap safe mode asks for. */
    private volatile long lastSample;
    private static final long REDUCED_SAMPLE_NANOS = java.util.concurrent.TimeUnit.SECONDS.toNanos(15);
    /** The text skins on this desktop, each its own small window of drawing, placed absolutely over the theme. */
    private final javafx.scene.layout.Pane skinLayer = new javafx.scene.layout.Pane();
    private final java.util.List<com.dsx.skins.SkinView> skinViews = new java.util.ArrayList<>();
    /** Where the next skin that has never been placed goes: a column clear of the icon grid, wrapping at the bottom. */
    private double skinColX;
    private double skinColY;
    private double skinColW;
    private volatile Snapshot latest;
    private volatile MediaSession.Now now = MediaSession.Now.none("Nothing is playing yet.");
    /** The owner's named per-element colours; empty means every element keeps the theme's own accent. */
    private ElementThemes elementThemes;
    /** Each element resolved to the theme it is drawn from: the look can come from another theme than the palette. */
    private DesktopThemeSpec clockSpec, dockSpec, widgetSpec, vizSpec;
    private volatile double[] bands;
    private DeepWalls animatedWalls;
    private javafx.scene.media.MediaPlayer videoPlayer;

    /**
     * Which half of the desktop this instance draws. The real desktop needs two windows: the wallpaper and theme
     * background behind the icons, which must never take a click, and the dock and widgets in front of the desktop,
     * which must take one. A node cannot live in two windows, so each window carries its own instance and each
     * instance draws only its half. The theme model and the renderer are the same for both.
     */
    public enum Surface { FULL, BACKGROUND_ONLY, OVERLAY_ONLY, DOCK_ONLY, WIDGETS_ONLY }

    private Surface surface = Surface.FULL;

    /** The dock's item buttons and the pages they open, in order, for the band that owns its clicks. */
    private final java.util.List<javafx.scene.Node> dockBoxes = new java.util.ArrayList<>();
    private final java.util.List<String> dockViews = new java.util.ArrayList<>();

    /** The dock band and its items, in screen coordinates, read from the live nodes when it is asked for. */
    private DockBand dockBand() {
        javafx.geometry.Bounds band = dock.localToScreen(dock.getBoundsInLocal());
        if (band == null) return null;
        java.util.List<DockBand.Item> items = new java.util.ArrayList<>();
        for (int i = 0; i < dockBoxes.size() && i < dockViews.size(); i++) {
            javafx.scene.Node box = dockBoxes.get(i);
            javafx.geometry.Bounds b = box.localToScreen(box.getBoundsInLocal());
            if (b == null) continue;
            items.add(new DockBand.Item(dockViews.get(i), b.getMinX(), b.getMinY(), b.getWidth(), b.getHeight()));
        }
        return new DockBand(band.getMinX(), band.getMinY(), band.getWidth(), band.getHeight(), items);
    }

    /** Every widget card this desktop built, so the layer window can be fitted around exactly what it draws. */
    private final java.util.List<javafx.scene.Node> widgetNodes = new java.util.ArrayList<>();

    /** True while a widget is being dragged: it may travel anywhere, so its window has to cover the screen. */
    private boolean widgetDrag;

    /** Sets which half this instance draws. Call it after the theme is set, so the visibility it applies sticks. */
    public void setSurface(Surface s) {
        this.surface = s == null ? Surface.FULL : s;
        // The palette depends on which surface this is, and the theme is applied before the surface is set, so it is
        // applied again here rather than left with the colour the full surface would have.
        if (spec != null) applyPalette();
        boolean bg = this.surface == Surface.BACKGROUND_ONLY;
        boolean overlay = this.surface == Surface.OVERLAY_ONLY;
        boolean dockOnly = this.surface == Surface.DOCK_ONLY;
        boolean widgetsOnly = this.surface == Surface.WIDGETS_ONLY;
        wallpaperLayer.setVisible(!overlay && !dockOnly && !widgetsOnly);
        wallpaperLayer.setManaged(!overlay && !dockOnly && !widgetsOnly);
        // The skins draw the desktop when they are on, so the cards stay out of their way - and this runs after the
        // constructor for every surface, which is where the earlier attempt was undone.
        boolean skinsDraw = !skinViews.isEmpty() && ctx.settings.getBool("desktop.skins.replaceCards", true);
        composition.setVisible(!bg && !dockOnly && !skinsDraw);
        composition.setManaged(!bg && !dockOnly && !skinsDraw);
        // Only one surface carries the skins; the background and the dock surfaces would otherwise draw a second and a
        // third copy of every skin in the same place.
        if (bg || dockOnly) {
            for (com.dsx.skins.SkinView v : skinViews) skinLayer.getChildren().remove(v);
        }
        dock.setVisible(!bg && !widgetsOnly);
        dock.setManaged(!bg && !widgetsOnly);
    }

    public Surface surface() { return surface; }

    /** The widget cards currently built, in the order they were added. */
    public java.util.List<javafx.scene.Node> widgetNodes() { return widgetNodes; }

    /** Whether a widget is being dragged right now. */
    public boolean widgetDragActive() { return widgetDrag; }

    public DesktopExperience(AppContext ctx, Shell shell) {
        this.media = ctx.media;
        this.ctx = ctx;
        this.shell = shell;
        this.weather = new WeatherService(ctx.settings);
        getStyleClass().add("desktop-experience");
        // The strip under the dock is the theme's own background, so the bar sits on the theme rather than on a cut
        // piece of its artwork.
        setBackground(new javafx.scene.layout.Background(new javafx.scene.layout.BackgroundFill(
                javafx.scene.paint.Color.web("#121212"), null, null)));
        wallpaperLayer.getStyleClass().add("desktop-wallpaper");
        // The wallpaper may only paint inside the pane. Without this, a wallpaper whose visible crop is smaller
        // than the node can spill past the pane's edge and appear as a block of its own artwork somewhere else
        // on the page, which is what theme 287 did below the pane's bottom edge.
        javafx.scene.shape.Rectangle wallpaperClip = new javafx.scene.shape.Rectangle();
        wallpaperClip.widthProperty().bind(wallpaperLayer.widthProperty());
        // The wallpaper is cut where the dock's strip begins rather than where its own node ends, so the bar never
        // splits a word or an edge of the artwork. The strip below is the theme's own background colour.
        wallpaperClip.heightProperty().bind(heightProperty().subtract(dock.heightProperty()));
        wallpaperLayer.setClip(wallpaperClip);
        // The wallpaper stops where the dock's strip begins, the way a maximised window stops at a taskbar: a word or
        // an edge of the artwork is never cut in half by the bar, and the strip under the bar is the theme's own
        // background colour, so there is no seam and no gap.
        javafx.scene.layout.StackPane.setAlignment(wallpaperLayer, Pos.TOP_CENTER);
        wallpaperLayer.maxHeightProperty().bind(heightProperty().subtract(dock.heightProperty()));
        wallpaperLayer.prefHeightProperty().bind(heightProperty().subtract(dock.heightProperty()));
        composition.setPadding(new Insets(26, 30, 26, 30));
        composition.setAlignment(Pos.CENTER_LEFT);
        // The desktop fills whatever it is put in. Without this the node keeps the size its contents ask for - the
        // wallpaper alone can ask for more than the window - and a container then centres that larger node, so every
        // element the composition places by a fraction of the window lands left and up of where it was put, and the
        // first and last elements hang outside the frame.
        setMinSize(0, 0);
        setMaxSize(Double.MAX_VALUE, Double.MAX_VALUE);

        BorderPane frame = new BorderPane();
        frame.getStyleClass().add("desktop-layer");
        frame.setCenter(composition);
        placeDock(frame);
        skinLayer.setPickOnBounds(false);
        getChildren().addAll(wallpaperLayer, frame, skinLayer);

        // The theme the desktop is set to, not the first in the catalogue: every instance used to load theme 01 and
        // then the chosen theme on top of it, so a start read "theme background 01" and "theme background 89" three
        // times each and the log never said plainly which one the layer was on. The fallback is still the first theme,
        // for a desktop that has chosen nothing.
        setTheme(themeFromSettings(ctx));

        Timeline tick = new Timeline(new KeyFrame(Duration.seconds(1), e -> tick()));
        tick.setCycleCount(Timeline.INDEFINITE);
        tick.play();
    }

    /** The desktop theme the settings name, or the first one this build carries. */
    private static DesktopThemeSpec themeFromSettings(AppContext ctx) {
        return DesktopThemes.specFor(ctx == null ? "" : ctx.settings.getString("desktop.experience.theme", ""));
    }

    public DesktopThemeSpec theme() { return spec; }

    /** Rebuilds the whole desktop for another theme. Nothing is carried over from the previous one. */
    public void setTheme(DesktopThemeSpec spec) {
        this.spec = spec;
        // The plate holds the previous theme's clock canvas, so it has to be rebuilt with the new one: reusing it
        // showed the old theme's clock face over the new theme's wallpaper.
        clockPlate = null;
        // A theme that carries an interface language switches the interface when it is applied, and the desktop
        // mirrors with it. The language then stays until it is changed in Settings: a theme is not a mode that
        // reverts behind the user's back when they move to a theme that carries no language.
        if (spec != null && spec.uiLanguage != null && !spec.uiLanguage.equals(com.dsx.i18n.I18n.code())) {
            com.dsx.i18n.I18n.set(spec.uiLanguage);
        }
        setNodeOrientation(com.dsx.i18n.I18n.rtl()
                ? javafx.geometry.NodeOrientation.RIGHT_TO_LEFT
                : javafx.geometry.NodeOrientation.LEFT_TO_RIGHT);
        stopWorker();
        if (animatedWalls != null) {
            animatedWalls.stop();
            animatedWalls = null;
        }
        composition.getChildren().clear();
        widgetNodes.clear();
        dock.getChildren().clear();
        liveUpdaters.clear();
        mediaLabels.clear();
        mediaBars.clear();
        mediaButtons.clear();
        mediaPlay = null;

        elementThemes = new ElementThemes(ctx.settings);
        clockSpec = elementThemes.specFor(ElementTheme.CLOCK, spec);
        dockSpec = elementThemes.specFor(ElementTheme.DOCK, spec);
        widgetSpec = elementThemes.specFor(ElementTheme.WIDGETS, spec);
        vizSpec = elementThemes.specFor(ElementTheme.VISUALIZER, spec);
        applyWallpaper();
        // The strip the dock sits in is the theme's own background colour: the wallpaper stops above it, so the bar
        // never cuts a word or an edge of the artwork in half, and there is no seam because the strip is the theme.
        setBackground(new javafx.scene.layout.Background(new javafx.scene.layout.BackgroundFill(
                javafx.scene.paint.Color.web(spec.background), null, null)));
        applyPalette();
        // The light/dark decision belongs to the surface the text sits on, not to the wallpaper's average: theme 146
        // is a dark navy theme whose wallpaper is bright on average, so the wallpaper made it a "light" theme and
        // drew black clock digits on a dark panel at 2.47:1. The card ink below already decided this way.
        double baseLuma = luminance(spec.background);
        lightTheme = baseLuma > 0.52;
        ink = lightTheme ? shadeHex(spec.background, 0.60) : spec.text;
        softInk = lightTheme ? shadeHex(spec.background, 0.80) : spec.text;
        // Card ink is decided from the surface the text actually sits on, not from the wallpaper. A bright
        // wallpaper over a mid-tone panel used to produce dark ink on a mid-tone card (theme 274 did exactly
        // that), because the light/dark decision came from the wallpaper and the card colour came from the palette.
        String cardSurface = lightTheme ? "#FFFFFF" : spec.panel;
        boolean cardIsLight = luminance(cardSurface) > 0.50;
        // Fit the card's inks to the card rather than to a fixed shade of the theme background: on a mid-tone
        // background the fixed 30% shade measured 5.40:1 on theme 259, just under the gate's floor, and the 55%
        // soft shade was thinner still.
        cardInk = cardIsLight ? fitShade(spec.background, 10.0) : spec.text;
        cardSoftInk = cardIsLight ? fitShade(spec.background, 7.0) : spec.text;

        int faceSize = switch (widgetSpec.layout) {
            case CENTER_ORBIT, RING_AROUND_CLOCK, DASHBOARD_SPLIT, TWO_PANEL, ASYMMETRIC -> 300;
            default -> 220;
        };
        // the clock's ink is decided by the brightness of the wallpaper it actually sits on, measured, not guessed
        // per theme: a dark theme with one bright band behind the clock would otherwise draw white on white
        // The clock sits on a scrim of the theme's own background (see centre), so the ground it must read against is
        // that background and not the wallpaper behind it: a measured wallpaper luma made the ink flip between themes
        // whose artwork happened to cross the threshold, and one flip made the digits invisible.
        // The clock is drawn on the desktop, not on a card: theme 146 has light cards but a dark navy desktop, and
        // weighing the panel put black digits on that navy band. The background decides, and where a wallpaper or a
        // plate covers the clock, that decides instead.
        clockDarkInk = lightTheme || luminance(spec.background) > 0.50;
        clock = new ClockFace(clockSpec, faceSize, clockDarkInk);
        // The date is one reading, not two: when the theme carries a date shape the clock drops its own date line,
        // because the same date printed twice, one under the other, reads as a mistake.
        if (widgetSpec.widgets.contains(DesktopThemeSpec.Widget.DATE)) clock.suppressDate();
        clock.getStyleClass().add("desktop-clock");

        composition.getChildren().add(buildLayout());
        // A clip is the backstop, not the fix: if any layout still overflows a narrow window, the card is cut at the
        // pane's edge instead of drawing over the sidebar. The measurement above is what keeps that from happening.
        javafx.scene.shape.Rectangle paneClip = new javafx.scene.shape.Rectangle();
        paneClip.widthProperty().bind(widthProperty());
        paneClip.heightProperty().bind(heightProperty());
        setClip(paneClip);
        buildDock();
        wireClockDrag(clock);
        buildTextSkins();
        Platform.runLater(() -> {
            applyCss();
            layout();
            refineClockInk();
            fitClockScrim();
            // A composition measures its elements before their own children have been laid out, so a card whose rows
            // are set larger by the theme's own type measures short on the first pass and its last row lands under the
            // dock. One more pass, once everything has a real size, places it by what it actually draws.
            composition.requestLayout();
            layout();
            if (Boolean.getBoolean("dsx.debug.wall")) {
                com.dsx.core.Log.info("wallpaper geometry: window " + Math.round(getWidth()) + "x" + Math.round(getHeight())
                        + " layer " + Math.round(wallpaperLayer.getWidth()) + "x" + Math.round(wallpaperLayer.getHeight())
                        + " dock " + Math.round(dock.getWidth()) + "x" + Math.round(dock.getHeight())
                        + " view " + (wallpaperView == null ? "none" : Math.round(wallpaperView.getFitWidth()) + "x"
                        + Math.round(wallpaperView.getFitHeight()))
                        + " deep " + (animatedWalls == null ? "none" : Math.round(animatedWalls.getWidth()) + "x"
                        + Math.round(animatedWalls.getHeight())));
            }
        });

        tick();
        startWorker();
    }

    // ------------------------------------------------------------------ widget mouse

    /** Where this widget's own state lives: per theme, so the same widget can sit elsewhere in another theme. */
    private String widgetKey(DesktopThemeSpec.Widget w) {
        return com.dsx.widgets.ThemeWidgets.key(spec == null ? 0 : spec.number, w);
    }

    /**
     * A widget on the real desktop answers the mouse. Right-click opens the widget's own menu - hide it, let clicks
     * pass through it, keep it above ordinary windows, put it back where it started - and dragging moves it where the
     * user drops it. Both are saved per theme, so a widget comes back where it was left instead of jumping home.
     */
    private void wireWidget(Node node, DesktopThemeSpec.Widget w) {
        if (!(node instanceof javafx.scene.layout.Region region)) return;
        final String key = widgetKey(w);
        String saved = ctx.settings.getString(key + ".offset", "");
        if (!saved.isBlank()) {
            String[] xy = saved.split(",");
            if (xy.length == 2) {
                try {
                    region.setTranslateX(Double.parseDouble(xy[0].trim()));
                    region.setTranslateY(Double.parseDouble(xy[1].trim()));
                } catch (RuntimeException ignored) {
                    // an unreadable offset leaves the widget in its layout position rather than off the screen
                }
            }
        }
        region.setPickOnBounds(true);
        final double[] drag = {0, 0, 0, 0, 1};
        final boolean[] moved = {false};
        region.setOnMousePressed(e -> {
            javafx.geometry.Point2D onScreen = region.localToScreen(e.getX(), e.getY());
            if (onScreen != null && DockBand.owns(onScreen.getX(), onScreen.getY())) {
                // The dock band belongs to the dock: the click is handed over and this card starts neither a drag nor
                // its menu, whatever level the two surfaces are at.
                if (e.getButton() == javafx.scene.input.MouseButton.PRIMARY) {
                    DockBand.clickAt(onScreen.getX(), onScreen.getY());
                }
                e.consume();
                return;
            }
            drag[0] = e.getScreenX();
            drag[1] = e.getScreenY();
            drag[2] = region.getTranslateX();
            drag[3] = region.getTranslateY();
            // A right-to-left parent lays its children out from the right, so a screen movement has to be mirrored for
            // the translation that moves the card: without this the card travelled against the hand.
            drag[4] = region.getEffectiveNodeOrientation() == javafx.geometry.NodeOrientation.RIGHT_TO_LEFT ? -1 : 1;
            moved[0] = false;
            if (e.getButton() == javafx.scene.input.MouseButton.PRIMARY) widgetDrag = true;
            if (Boolean.getBoolean("dsx.debug.mouse")) {
                com.dsx.core.Log.info("widget press " + w + " button=" + e.getButton() + " surface=" + surface
                        + " scene=" + Math.round(e.getSceneX()) + "," + Math.round(e.getSceneY()));
            }
            if (e.getButton() == javafx.scene.input.MouseButton.SECONDARY) widgetMenu(region, w, key);
        });
        region.setOnMouseDragged(e -> {
            if (e.getButton() != javafx.scene.input.MouseButton.PRIMARY) return;
            double dx = (e.getScreenX() - drag[0]) * drag[4];
            double dy = e.getScreenY() - drag[1];
            if (Math.abs(dx) + Math.abs(dy) > 3) moved[0] = true;
            if (!moved[0]) return;
            region.setTranslateX(drag[2] + dx);
            region.setTranslateY(drag[3] + dy);
            e.consume();
        });
        region.setOnMouseReleased(e -> {
            widgetDrag = false;
            if (!moved[0]) return;
            ctx.settings.set(key + ".offset",
                    Math.round(region.getTranslateX()) + "," + Math.round(region.getTranslateY()));
            ctx.settings.save();
        });
    }

    /**
     * The title of the window that holds this node. Pass-through finds a window by its title, so a title taken from a
     * constant instead of from the window itself names nothing and the platform call fails silently.
     */
    private static String surfaceTitleOf(Node node) {
        try {
            if (node != null && node.getScene() != null
                    && node.getScene().getWindow() instanceof javafx.stage.Stage stage
                    && stage.getTitle() != null && !stage.getTitle().isBlank()) {
                return stage.getTitle();
            }
        } catch (RuntimeException notYetInAWindow) {
            // A node added to the scene later still has to answer with the surface it will live in.
        }
        return com.dsx.desktop.windows.DesktopLayerWindow.surfaceTitle();
    }

    /** The menu a widget shows when it is right-clicked on the desktop. */
    private void widgetMenu(Node node, DesktopThemeSpec.Widget w, String key) {
        javafx.scene.control.ContextMenu menu = new javafx.scene.control.ContextMenu();
        menu.getStyleClass().add("widget-menu");
        javafx.scene.control.MenuItem hide = new javafx.scene.control.MenuItem(T.t("Hide this widget"));
        hide.setOnAction(a -> {
            // The rule lives in ThemeWidgets, which is also where the Widget Studio's way back reads from: the
            // message used to promise the widget stayed in the Studio, and the Studio could not see it at all.
            String said = com.dsx.widgets.ThemeWidgets.hide(ctx.settings, spec, w);
            if (node.getParent() instanceof javafx.scene.layout.Pane parent) parent.getChildren().remove(node);
            com.dsx.core.Log.info("desktop widget " + w + " hidden on theme " + (spec == null ? 0 : spec.number)
                    + ": " + said);
        });
        javafx.scene.control.MenuItem through = new javafx.scene.control.MenuItem(com.dsx.i18n.T.t("Let clicks pass through"));
        boolean canPass = ClickThrough.supported();
        through.setDisable(!canPass);
        if (!canPass) through.setText(com.dsx.i18n.T.t("Let clicks pass through (this machine cannot)"));
        through.setOnAction(a -> {
            boolean on = !"true".equals(ctx.settings.getString("desktop.widgets.clickThrough", "false"));
            // The window this has to act on is the one holding the widget, and it is not called "RYXO Desktop
            // Widgets": the dock and the themed widgets are drawn by one surface titled DOCK_TITLE, so the old
            // literal named a window that does not exist, FindWindow returned null, and pass-through could never be
            // applied from here. Ask the node's own window, and fall back to the surface's title.
            String target = surfaceTitleOf(node);
            boolean done = ClickThrough.apply(target, on);
            if (done) {
                ctx.settings.set("desktop.widgets.clickThrough", on ? "true" : "false");
                ctx.settings.save();
            }
            com.dsx.core.Log.info("desktop widgets click-through " + (on ? "on" : "off") + " for window \""
                    + target + "\": "
                    + (done ? "applied to the widget surface" : "not applied, " + ClickThrough.why()));
        });
        javafx.scene.control.MenuItem above = new javafx.scene.control.MenuItem(T.t("Keep widgets above ordinary windows"));
        above.setOnAction(a -> {
            boolean on = !"true".equals(ctx.settings.getString("desktop.widgets.aboveWindows", "false"));
            ctx.settings.set("desktop.widgets.aboveWindows", on ? "true" : "false");
            ctx.settings.save();
            com.dsx.ui.DsxApp.refreshDesktopLayer();
            com.dsx.core.Log.info("desktop widgets above ordinary windows: " + (on ? "on" : "off")
                    + ", applied to the widget surface");
        });
        javafx.scene.control.MenuItem home = new javafx.scene.control.MenuItem(T.t("Put this widget back where it started"));
        home.setOnAction(a -> {
            if (node instanceof javafx.scene.layout.Region r) {
                r.setTranslateX(0);
                r.setTranslateY(0);
            }
            ctx.settings.set(key + ".offset", "");
            ctx.settings.save();
        });
        menu.getItems().addAll(hide, through, above, home);
        if (Boolean.getBoolean("dsx.debug.mouse")) {
            com.dsx.core.Log.info("widget menu opened for " + w + " with " + menu.getItems().size() + " items");
        }
        menu.show(node, javafx.geometry.Side.BOTTOM, 0, 0);
    }

    // ------------------------------------------------------------------ layout

    /**
     * The theme as a composition: one hero, the rest quiet, nothing stretched.
     *
     * <p>This is the shape work's real home. The card layouts distribute space, which turns every element into the same
     * rectangle whatever it is drawn as; here each element keeps the size its shape asks for and the composition only
     * decides where it lands, so a dial stays a dial and a rail stays a rail.
     */
    private Node buildComposition(List<DesktopThemeSpec.Widget> others) {
        if (spec == null) return null;
        String name = DesktopComposition.forTheme(spec.number, spec.category.ordinal());
        DesktopComposition comp = new DesktopComposition(name);
        // The composition is the surface, not a box inside it: its fractions are fractions of the window, so it has to
        // be given the window's size before anything can be placed by it.
        comp.prefWidthProperty().bind(widthProperty());
        comp.prefHeightProperty().bind(heightProperty());
        ShapeLibrary.Ink ink = shapeInk();
        List<ShapeLibrary.Piece> shapes = ShapeLibrary.all(ink);
        if (shapes.isEmpty()) return null;

        // The surface the theme's own artwork owns is occupied ground: a scene declares where its picture is and the
        // composition keeps every reading off it. The dock's footprint is reserved the same way, because an element
        // that reaches under the dock is hidden on one theme and clear on the next.
        DesktopThemeSpec.Artwork art = spec.scene.artwork();
        comp.reserve(art.x0(), art.y0(), art.x1(), art.y1());
        comp.dockFootprint(() -> dock.isVisible() ? dock.getHeight() + 10 : 0,
                ctx.settings.getString("desktop.dock.edge", "bottom"));

        int count = others.size();
        // A theme with only a few readings must not scatter them to the corners and leave the middle bare: the hero
        // grows to carry its region, and the readings gather around it instead of running to the edges.
        double heroScale = count <= 4 ? 1.45 : 1.0;

        // the hero: the clock, the one loud thing, placed by the composition
        if (count <= 4) {
            // With only a few readings the hero carries the middle of the surface: a clock in one corner and three
            // small things in the other three leaves the screen looking like a template with nothing in it yet.
            clock.setScaleX(heroScale);
            clock.setScaleY(heroScale);
            boolean band = art.y1() > 0.5 && art.y0() > 0.05 && art.y0() < 0.45 && art.y1() < 0.98;
            comp.place(clock, 0.42, band ? Math.max(0.16, art.y0() * 0.45) : 0.36,
                    DesktopComposition.Anchor.CENTRE);
        } else switch (name) {
            case "hero-left" -> comp.place(clock, 0.07, 0.34, DesktopComposition.Anchor.CENTRE);
            case "hero-centre" -> comp.place(clock, 0.50, 0.40, DesktopComposition.Anchor.CENTRE);
            case "corner-cluster" -> comp.place(clock, 0.08, 0.16, DesktopComposition.Anchor.TOP_LEFT);
            case "arc" -> comp.place(clock, 0.50, 0.30, DesktopComposition.Anchor.CENTRE);
            case "hud-rows" -> {
                // the hero carries the left half, so it is drawn larger than the reading it would be in a row
                clock.setScaleX(1.30);
                clock.setScaleY(1.30);
                comp.place(clock, 0.10, 0.50, DesktopComposition.Anchor.CENTRE);
            }
            default -> comp.place(clock, 0.50, 0.44, DesktopComposition.Anchor.CENTRE);
        }

        com.dsx.core.Log.info("desktop composition: theme " + spec.number + " drawn as " + name
                + " with " + count + " widget(s)");
        int i = 0;
        for (DesktopThemeSpec.Widget w : others) {
            Node made = tile(w);
            if (made == null || !made.isVisible()) continue;
            ShapeLibrary.Piece shape = shapeFor(w, shapes);
            Node element;
            if (made instanceof ShapeLibrary.Shaped) {
                element = made;
            } else if (readingFitsFace(made, w, shape)) {
                element = ShapeLibrary.place(shape, stripCard(made, shape));
            } else {
                // a reading too long for the face goes in a band outside it, so it is neither clipped nor shrunk
                element = ShapeLibrary.placeOutside(shape, stripCard(made, shape));
            }
            placeElement(comp, name, element, i, count, count <= 4, art.y0(), art.y1());
            if (Boolean.getBoolean("dsx.debug.composition")) {
                element.applyCss();
                com.dsx.core.Log.info("composition element theme " + spec.number + " " + w
                        + " pref " + Math.round(element.prefWidth(-1)) + "x" + Math.round(element.prefHeight(-1))
                        + " drawn " + Math.round(element.getLayoutBounds().getWidth()) + "x"
                        + Math.round(element.getLayoutBounds().getHeight()));
            }
            i++;
        }
        // The ink a reading is drawn in is chosen against the wallpaper behind it, once, after the elements have been
        // placed. A theme's own text colour is chosen against its background, not against the bright artwork a reading
        // happens to land on: on the mint theme white readings vanished into the background, and on the green one the
        // calendar's rows crossed a lit panel and could not be read. Each reading is now given the ink its own ground
        // can carry - dark ink on a bright ground, light ink on a dark one - without adding a card or a scrim.
        final DesktopComposition placed = comp;
        composed = comp;
        // Decided on the composition's own post-layout signal, not on a guessed delay: the readings are placed by this
        // method and have no box until they are laid out, and a delay tuned on a fast machine measures nothing on a
        // slow one. By the time this runs the boxes are the boxes the words are drawn in.
        comp.afterLayout(() -> fitInkToWallpaper(placed));
        return comp;
    }

    /**
     * Fits each reading's ink to the artwork it actually landed on.
     *
     * <p>The wallpaper is stretched across the desktop, so a reading's place in the composition is its place in the
     * image. The image is sampled under the reading and the ink is chosen for that ground, which is the only ground the
     * reading is ever drawn on once its card is gone.
     */
    private void fitInkToWallpaper(DesktopComposition comp) {
        Image art = wallpaperImage;
        if (art == null || comp == null || art.getWidth() <= 0) return;
        // The boxes are read after a layout pass: run before it, every reading still has a box of nothing, and the
        // only element that could be measured was the one that lays itself out early. Laid out first, each reading
        // reports the box its words actually occupy.
        double compW = comp.getWidth() > 0 ? comp.getWidth() : comp.getLayoutBounds().getWidth();
        double compH = comp.getHeight() > 0 ? comp.getHeight() : comp.getLayoutBounds().getHeight();
        if (compW <= 0 || compH <= 0) return;
        for (Node element : comp.getChildrenUnmodifiable()) {
            javafx.geometry.Bounds box = element.getBoundsInParent();
            if (box.getWidth() <= 0 || box.getHeight() <= 0) continue;
            double[] ground = groundStats(art, box, compW, compH);
            if (ground == null) continue;
            double luma = ground[0];
            boolean lightInk = luma > 0.55;
            // The ink decided here is the ink the reading is drawn in, from now on: it is stored on every label and
            // the reading's own repaints are forced back to it, so the colour that was measured and the colour on
            // screen cannot be two different inks.
            String ink = lightInk ? "#101010" : "#F4F4F4";
            markInk(element, ink);
            // An instrument that draws its own face grounds itself: a dial has its disc, a ring has its track, a
            // capsule its plate, bars their trough. Those read on any artwork because they bring their own ground, and
            // fitting their ink to the wallpaper took them backwards - theme 88's dial became a pale disc on a pale
            // patch and its ring a dark ring on a dark stripe. Only a mark drawn bare on the artwork, with no face
            // behind it, is judged against the ground. The rest keep the theme's ink untouched.
            fitBareMarks(element, ground, lightInk);
            // The audio visualizer, which also draws bare. Every other instrument brings a face of its
            // own - a disc, a track, a plate, a trough - and keeps the theme's ink untouched.
            if (spectrum != null && within(element, spectrum)) {
                // The visualizer is measured over its own box, not the reading's: the media card is far wider than
                // the bars, and the mean of the whole card hid the one bright patch the bars actually cross.
                javafx.geometry.Bounds own = comp.sceneToLocal(
                        spectrum.localToScene(spectrum.getBoundsInLocal()));
                double[] under = groundStats(art, own, compW, compH);
                if (under != null) spectrumGround = under;
            }
            // A reading needs a ground of its own only where the artwork fights it: the ink cannot carry enough
            // contrast against what is under it, or the artwork changes brightness across the words so no single ink
            // can. On flat, quiet artwork nothing is drawn and the type sits straight on the wallpaper.
            double inkLuma = lightInk ? 0.055 : 0.93;
            double contrast = (Math.max(inkLuma, luma) + 0.05) / (Math.min(inkLuma, luma) + 0.05);
            boolean busy = (ground[2] - ground[1]) > 0.34;
            // How badly the pixel that most fights this ink fights it, not only the average and not the friendly
            // extreme: a reading drawn across lit windows averages as dark as the night around them and still has
            // white glyphs on white glass. Dark ink is fought by the darkest sample under it, light ink by the
            // brightest - the other way round read the friendly pixel and drew a halo on artwork that needed none.
            double worstGround = lightInk ? ground[2] : ground[1];
            double worst = (Math.max(inkLuma, worstGround) + 0.05) / (Math.min(inkLuma, worstGround) + 0.05);
            // The share of the words' ground that fights the ink says the same thing as the worst pixel, but about
            // the whole box rather than one sample: a reading with a fifth of its ground unreadable is a reading with
            // an edge, whatever its mean says.
            double fought = lightInk ? ground[3] : ground[4];
            applyGround(element, contrast < 4.5 || busy || fought > 0.15, worst < 2.5);
        }
    }

    /**
     * What the wallpaper is doing under one element: mean brightness, darkest sample, brightest sample.
     *
     * <p>The mean decides the ink. The spread decides whether any one ink can work at all: a reading laid across the
     * lit edge of a panel has bright pixels under one word and dark ones under the next, so the reading is measured
     * against the whole box it occupies rather than a single point.
     *
     * @return {mean, min, max}, or null when the sample says nothing
     */
    private static double[] groundStats(Image art, javafx.geometry.Bounds box, double compW, double compH) {
        double x0 = Math.max(0, box.getMinX()), y0 = Math.max(0, box.getMinY());
        double x1 = Math.min(compW, box.getMaxX()), y1 = Math.min(compH, box.getMaxY());
        if (x1 <= x0 || y1 <= y0) return null;
        javafx.scene.image.PixelReader px = art.getPixelReader();
        if (px == null) return null;
        double total = 0, lo = 1, hi = 0;
        int taken = 0, badLight = 0, badDark = 0;
        // Dense enough to see what the words actually sit on: a five-by-five grid stepped straight past the lit
        // windows of a city theme and read a dark, quiet ground under a reading drawn across bright glass.
        final int grid = 13;
        for (int gx = 0; gx < grid; gx++) {
            for (int gy = 0; gy < grid; gy++) {
                double fx = x0 + (x1 - x0) * (gx + 0.5) / grid;
                double fy = y0 + (y1 - y0) * (gy + 0.5) / grid;
                int ix = (int) Math.min(art.getWidth() - 1, Math.max(0, fx / compW * art.getWidth()));
                int iy = (int) Math.min(art.getHeight() - 1, Math.max(0, fy / compH * art.getHeight()));
                javafx.scene.paint.Color c = px.getColor(ix, iy);
                if (c == null) continue;
                double l = 0.2126 * c.getRed() + 0.7152 * c.getGreen() + 0.0722 * c.getBlue();
                total += l;
                lo = Math.min(lo, l);
                hi = Math.max(hi, l);
                // A sample the ink cannot carry: light ink needs a dark ground under it, dark ink a light one. Counted
                // here so a reading whose ground fights it in a fifth of its box is given an edge even when the mean
                // and the extremes both look friendly - on theme 158 the calendar's rows cross the wallpaper's own
                // black rules, and a mean over grey cells with two black hairlines in it said nothing was wrong.
                if ((0.93 + 0.05) / (l + 0.05) < 2.5) badLight++;
                if ((l + 0.05) / (0.055 + 0.05) < 2.5) badDark++;
                taken++;
            }
        }
        return taken == 0 ? null
                : new double[] {total / taken, lo, hi, badLight / (double) taken, badDark / (double) taken};
    }

    /** The region the reading's words are drawn in, under whatever wrapper a shape placed them. */
    private static javafx.scene.layout.Region readingRoot(Node node) {
        if (node instanceof javafx.scene.layout.Region r && r.getProperties().containsKey("dsx.readingRoot")) return r;
        if (node instanceof javafx.scene.Parent p) {
            for (Node child : p.getChildrenUnmodifiable()) {
                javafx.scene.layout.Region found = readingRoot(child);
                if (found != null) return found;
            }
        }
        return node instanceof javafx.scene.layout.Region r2 ? r2 : null;
    }

    /**
     * Gives a reading its own ground, or takes it away.
     *
     * <p>The ground is the theme's surface, faded out at the rim so it reads as the light falling off rather than as a
     * card with edges. It is drawn only where the artwork behind the reading would otherwise win.
     */
    private void applyGround(Node node, boolean needed, boolean hard) {
        Object decided = node.getProperties().get("dsx.artworkInk");
        boolean lightInk = decided instanceof String s2 && s2.startsWith("#F");
        setEdge(node, needed, lightInk, hard);
    }

    /**
     * Gives the words their own edge, or takes it away.
     *
     * <p>A plate behind a reading is a card however soft it is drawn, and a card is what this theme has been trying to
     * get away from. Where the artwork fights the words, the words carry a shadow instead: dark under light type, a
     * light one under dark type, on the glyphs themselves. Nothing is drawn behind them, so the surface keeps no
     * boxes, and the effect is the toolkit's own rather than a stylesheet gradient it silently ignores.
     */
    private void setEdge(Node node, boolean needed, boolean lightInk, boolean hard) {
        // A reading that brings its own ground needs no edge: the words sit on a plate, a button, a card, and a
        // shadow under them only eats into the plate. On theme 158 the white edge swallowed the words of the task
        // button whole, because the button's own dark fill was already the contrast the words needed.
        if (hasOwnGround(node)) {
            clearEdge(node);
            return;
        }
        if (node instanceof javafx.scene.control.Labeled l) {
            l.setEffect(needed ? edgeShadow(lightInk, hard, l.getFont()) : null);
        } else if (node instanceof javafx.scene.text.Text t) {
            t.setEffect(needed ? edgeShadow(lightInk, hard, t.getFont()) : null);
        }
        if (node instanceof javafx.scene.Parent p) {
            for (Node child : p.getChildrenUnmodifiable()) setEdge(child, needed, lightInk, hard);
        }
    }

    /** True when this node paints a surface of its own behind whatever it holds. */
    private static boolean hasOwnGround(Node node) {
        return node instanceof javafx.scene.layout.Region r && r.getBackground() != null
                && !r.getBackground().getFills().isEmpty()
                && r.getBackground().getFills().get(0).getFill() instanceof javafx.scene.paint.Color c
                && c.getOpacity() > 0.05;
    }

    private static void clearEdge(Node node) {
        if (node instanceof javafx.scene.control.Labeled l) l.setEffect(null);
        else if (node instanceof javafx.scene.text.Text t) t.setEffect(null);
        if (node instanceof javafx.scene.Parent p) {
            for (Node child : p.getChildrenUnmodifiable()) clearEdge(child);
        }
    }

    /**
     * The edge the words carry. Soft where the artwork is merely uneven; where a bright pixel sits directly under
     * light type the same shadow is tightened to a close halo so the glyph still has a dark line around it.
     */
    private static javafx.scene.effect.DropShadow edgeShadow(boolean lightInk, boolean hard, javafx.scene.text.Font font) {
        // The edge is the size of the thing it edges. A ten-pixel caption under the reading's seven-pixel glow came
        // out as a smudge of light on theme 88: the halo was wider than the glyph it was supposed to separate, so the
        // letters dissolved into their own glow. Small type gets a tight outline that follows the glyph; the readings
        // themselves keep the soft one.
        boolean small = font != null && font.getSize() < 13.5;
        // The edge is as wide as the letters are big. A seven-pixel glow under sixty-pixel clock digits is a hairline
        // against glyphs that broad, so the one reading a theme puts in the middle of the screen was the one the
        // artwork could still swallow - on theme 284 the white clock sat in a lit gold glow. Large type takes an
        // edge scaled to its own size.
        double size = font != null ? font.getSize() : 13;
        javafx.scene.effect.DropShadow shadow = new javafx.scene.effect.DropShadow();
        shadow.setRadius(small ? 2.0 : Math.max(7, size * 0.16));
        shadow.setSpread(small ? 0.9 : 0.45);
        shadow.setOffsetY(small ? 0 : 1);
        shadow.setColor(lightInk ? javafx.scene.paint.Color.rgb(0, 0, 0, 0.85)
                : javafx.scene.paint.Color.rgb(255, 255, 255, 0.9));
        if (hard) {
            javafx.scene.effect.DropShadow halo = new javafx.scene.effect.DropShadow();
            halo.setRadius(small ? 2.5 : Math.max(2.5, size * 0.10));
            halo.setSpread(1.0);
            halo.setOffsetY(0);
            halo.setColor(lightInk ? javafx.scene.paint.Color.rgb(0, 0, 0, 0.95)
                    : javafx.scene.paint.Color.rgb(255, 255, 255, 0.95));
            halo.setInput(shadow);
            return halo;
        }
        return shadow;
    }

    /**
     * Fits the marks of a piece that draws bare on the artwork - the waveform strip - and nothing else.
     *
     * <p>Every other instrument here brings a face of its own, and fitting those took them backwards: theme 88's dial
     * became a pale disc on a pale patch. A bare strip has no ground of its own, so its colour is moved in lightness,
     * keeping its alpha, until it clears the brightest pixel it crosses, and it carries an edge where the artwork is
     * uneven - the same treatment the words get, for the same reason.
     */
    private void fitBareMarks(Node node, double[] ground, boolean lightInk) {
        if (Boolean.TRUE.equals(node.getProperties().get("dsx.bare"))) {
            fitMarkColours(node, ground, lightInk);
            if (ground[2] - ground[1] > 0.34) {
                javafx.scene.effect.DropShadow edge = new javafx.scene.effect.DropShadow();
                edge.setRadius(4);
                edge.setSpread(0.55);
                edge.setOffsetY(0);
                // The edge sits against the mark, not against the ground: dark bars take a light edge.
                edge.setColor(lightInk ? Color.rgb(255, 255, 255, 0.85) : Color.rgb(0, 0, 0, 0.8));
                node.setEffect(edge);
            }
        }
        if (node instanceof javafx.scene.Parent p) {
            for (Node child : p.getChildrenUnmodifiable()) fitBareMarks(child, ground, lightInk);
        }
    }

    private void fitMarkColours(Node node, double[] ground, boolean lightInk) {
        if (node instanceof javafx.scene.shape.Shape shape) {
            if (shape.getFill() instanceof Color fill && fill.getOpacity() > 0.02) {
                shape.setFill(fitPaint(fill, ground, lightInk));
            }
            if (shape.getStroke() instanceof Color stroke && stroke.getOpacity() > 0.02) {
                shape.setStroke(fitPaint(stroke, ground, lightInk));
            }
        }
        if (node instanceof javafx.scene.Parent p) {
            for (Node child : p.getChildrenUnmodifiable()) fitMarkColours(child, ground, lightInk);
        }
    }

    /** One mark's colour, moved in lightness only as far as the ground under it requires. */
    private static Color fitPaint(Color mark, double[] ground, boolean lightInk) {
        double l = lumaOf(mark);
        double worst = lightInk ? ground[2] : ground[1];
        if (ratio(l, worst) >= 3.0) return mark;
        Color target = lightInk ? Color.web("#101010") : Color.web("#F4F4F4");
        for (double f = 0.15; f <= 1.0001; f += 0.15) {
            Color mix = mark.interpolate(target, f);
            if (ratio(lumaOf(mix), worst) >= 3.0) {
                return Color.color(mix.getRed(), mix.getGreen(), mix.getBlue(), mark.getOpacity());
            }
        }
        return Color.color(target.getRed(), target.getGreen(), target.getBlue(), mark.getOpacity());
    }

    private static double lumaOf(Color c) {
        return 0.2126 * c.getRed() + 0.7152 * c.getGreen() + 0.0722 * c.getBlue();
    }

    private static double ratio(double a, double b) {
        return (Math.max(a, b) + 0.05) / (Math.min(a, b) + 0.05);
    }

    /** Whether a node sits inside another, so the visualizer can be told about the ground it landed on. */
    private static boolean within(Node ancestor, Node node) {
        for (Node n = node; n != null; n = n.getParent()) {
            if (n == ancestor) return true;
        }
        return false;
    }

    /** Sets one reading's text to a given ink, whatever the theme's own text colour is. */
    private void setInk(Node node, String colour) {
        if (node instanceof javafx.scene.text.Text t) {
            t.setFill(javafx.scene.paint.Color.web(colour));
            return;
        }
        if (node instanceof javafx.scene.control.Labeled l) {
            l.getProperties().put("dsx.artworkInk", colour);
            l.setStyle("-fx-text-fill: " + colour + "; -fx-background-color: transparent;");
        }
        if (node instanceof javafx.scene.Parent p) {
            for (Node child : p.getChildrenUnmodifiable()) setInk(child, colour);
        }
    }

    /**
     * The shape a reading is drawn in, chosen by what the reading is rather than by arithmetic.
     *
     * <p>A percentage with a needle reads as a dial, a share of a whole reads as a ring, a rate reads as an arc, a
     * capacity reads as a scale, a list reads as a grid, and a title with a line of text reads as nothing at all. Two
     * shapes are offered per reading and the theme's number picks between them, so the library still varies from theme
     * to theme without a value ever landing in a shape that says the wrong thing about it.
     */
    private ShapeLibrary.Piece shapeFor(DesktopThemeSpec.Widget w, List<ShapeLibrary.Piece> shapes) {
        String[] ids = switch (w) {
            case CPU, GPU -> new String[]{"tick-dial", "sunburst-disc"};
            case RAM -> new String[]{"segments", "ring-label"};
            case STORAGE -> new String[]{"capsule-ticks", "bars"};
            case NETWORK -> new String[]{"arc-gauge", "brackets"};
            case TEMPERATURE -> new String[]{"arc-gauge", "tick-dial"};
            case WEATHER, SUN_POSITION, MOON_PHASE -> new String[]{"bare", "ticker"};
            case TASKS -> new String[]{"notch", "brackets"};
            case CALENDAR -> new String[]{"calendar-grid", "notch"};
            case NOTES, QUICK_INFO, DATE -> new String[]{"bevel", "brackets"};
            case MEDIA -> new String[]{"wave-strip", "sunburst-disc"};
            case STAR_MAP -> new String[]{"radar", "type-stack"};
            default -> new String[]{"bevel", "notch"};
        };
        String id = ids[Math.floorMod(spec.number + w.ordinal(), ids.length)];
        for (ShapeLibrary.Piece p : shapes) if (p.id().equals(id)) return p;
        return shapes.get(Math.floorMod(spec.number, shapes.size()));
    }

    /**
     * Places one shaped element by the composition's own arrangement.
     *
     * <p>Each arrangement is a rule over the element's index and the number of elements, not a table of pixel offsets:
     * the arc is a real arc, the rows are real rows, and a theme with four widgets and a theme with six both read as
     * the same composition rather than one of them running off the edge.
     */
    private void placeElement(DesktopComposition comp, String name, Node element, int i, int count, boolean few,
                              double artTop, double artBottom) {
        int n = Math.max(1, count);
        // A scene that owns a band across the middle leaves two open regions, above it and below it. Putting every
        // reading under the band leaves the top half of the screen empty, so the readings are split between the two.
        boolean middleBand = artBottom > 0.5 && artTop > 0.05 && artTop < 0.45 && artBottom < 0.98;
        if (few && middleBand) {
            int above = (n + 1) / 2;
            boolean up = i < above;
            int idx = up ? i : i - above;
            int cnt = Math.max(1, up ? above : n - above);
            double span = Math.min(0.60, 0.24 * cnt);
            double x = 0.42 - span / 2 + (cnt == 1 ? span / 2 : span * idx / (cnt - 1));
            double y = up ? Math.max(0.06, artTop * 0.45) : Math.min(0.93, artBottom + (1 - artBottom) * 0.45);
            comp.place(element, x, y, DesktopComposition.Anchor.CENTRE);
            return;
        }
        if (few) {
            // Few readings: one row under the hero, inside the middle of the surface. Four small things in four
            // corners leave the middle of the screen empty, which reads as unfinished rather than as quiet.
            double span = Math.min(0.56, 0.19 * n);
            double x = 0.42 - span / 2 + (n == 1 ? span / 2 : span * i / (n - 1));
            comp.place(element, x, 0.78, DesktopComposition.Anchor.CENTRE);
            return;
        }
        // Readings go round the hero on both sides, down the full height, so a theme with six of them does not leave
        // half the surface bare with everything stacked in one column. The arrangement still decides where the two
        // columns sit, so two themes of one category are not the same picture.
        // Where the columns go depends on where the hero already is: a column on the same side as the hero would be
        // laid over it, so the readings take the open side first and the far side second.
        double heroX = comp.heroX();
        double[] columns = heroX < 0.35 ? new double[] {0.46, 0.80}
                : heroX > 0.65 ? new double[] {0.20, 0.54}
                : new double[] {0.20, 0.80};
        int leftCount = (n + 1) / 2;
        boolean leftSide = i % 2 == 0;
        int idx = i / 2;
        int cnt = Math.max(1, leftSide ? leftCount : n - leftCount);
        double y = cnt == 1 ? 0.5 : 0.13 + 0.74 * idx / (double) (cnt - 1);
        comp.place(element, columns[leftSide ? 0 : 1], y, DesktopComposition.Anchor.CENTRE);
    }

    /** The arrangement's own pattern, used only when the count is small enough for a single column to look right. */
    private void placeByPattern(DesktopComposition comp, String name, Node element, int i, int count) {
        int n = Math.max(1, count);
        switch (name) {
            case "hero-left" -> comp.place(element, 0.94, 0.10 + (0.80 * i) / Math.max(1, n - 1),
                    DesktopComposition.Anchor.TOP_RIGHT);
            case "hero-centre" -> {
                double span = Math.min(0.76, 0.17 * n);
                double x = 0.5 - span / 2 + (n == 1 ? span / 2 : span * i / (n - 1));
                comp.place(element, x, 0.92, DesktopComposition.Anchor.BOTTOM_LEFT);
            }
            case "corner-cluster" -> comp.place(element, 0.94, 0.94 - (0.66 * i) / Math.max(1, n - 1),
                    DesktopComposition.Anchor.BOTTOM_RIGHT);
            case "arc" -> {
                // a real arc under the hero: the elements sit on an ellipse, spread across its lower half
                double t = n == 1 ? Math.PI / 2 : Math.PI * (1.0 - i / (double) (n - 1));
                double x = 0.50 - 0.28 * Math.cos(t);
                double y = 0.68 + 0.18 * Math.sin(t);
                comp.place(element, x, y, DesktopComposition.Anchor.CENTRE);
            }
            case "hud-rows" -> {
                // The hero holds the left half at mid height, and the readings run down the right half in two columns.
                // A row of readings across the top third leaves two thirds of the surface empty, which reads as an
                // unfinished screen rather than as a quiet one: the readings take the full height instead.
                int cols = 2;
                int col = i % cols, row = i / cols;
                int rows = Math.max(1, (n + cols - 1) / cols);
                double y = rows == 1 ? 0.50 : 0.20 + 0.60 * row / (double) (rows - 1);
                comp.place(element, 0.50 + col * 0.24, y, DesktopComposition.Anchor.CENTRE);
            }
            default -> {
                double span = Math.min(0.80, 0.15 * n);
                double x = 0.10 + (n == 1 ? 0 : span * i / (n - 1));
                comp.place(element, x, 0.94, DesktopComposition.Anchor.BOTTOM_LEFT);
            }
        }
    }

    /**
     * Whether a reading fits the face of the shape it was given.
     *
     * <p>The question is the reading's own length against the width the shape can show at a readable size, not which
     * shape it is: "21% (1 cores)" fits a disc, and "Nothing is playing. Start a track and it appears here." does not
     * fit any face, so that one is drawn in a band outside its shape instead of being cut down to fit.
     */
    private boolean readingFitsFace(Node made, DesktopThemeSpec.Widget w, ShapeLibrary.Piece piece) {
        // A widget carries its label and its padding, so its own width says little about whether its words can be read
        // in a face - a wide card holding one short number is still a short reading, and a narrow card holding a
        // sentence is still a sentence. What separates the two cases is the length of the reading alone: a number, a
        // percentage, a count, a date all fit a face at a readable size, and a sentence does not fit any face at any
        // size worth reading, so the length decides and nothing about the shape or the card gets a vote.
        // A media tile and a note are built before their reading exists - the idle line and the track line are written
        // in later, once a session is known - so their measured text at this moment is short and says nothing. Those
        // two are sentences by nature and always go in a band; everything else is measured against the room the shape
        // says its face has, which is the one place that knows it.
        if (w == DesktopThemeSpec.Widget.MEDIA || w == DesktopThemeSpec.Widget.NOTES) return false;
        // A reading that is written by a tick cannot be promised a face. The card is measured before the first tick,
        // when it holds a placeholder, and the tick writes something longer: the memory ring was let in holding "--%"
        // and then printed "33% 0.6 GB / 1.0 GB" across its own arc. Every reading whose number comes from the machine
        // as it runs is set beside its shape, which is the reference itself: a ring filled to its share with the number
        // next to it, a dial with a needle and its percentage alongside. A reading that is fixed before it is drawn -
        // the clock, the date, the moon's phase - is measured and may sit inside.
        switch (w) {
            case CPU, GPU, RAM, STORAGE, NETWORK, TEMPERATURE, WEATHER, TASKS, CALENDAR, QUICK_INFO -> {
                return false;
            }
            default -> {
            }
        }
        ShapeLibrary.Face face = piece.face();
        // Measured from the words themselves, not from the card's preferred size. Before the toolkit has styled the
        // card its preferred size is not the size the words will be drawn at, and every attempt to use it decided the
        // wrong way: readings that fitted were pushed out, and readings that did not fit were drawn across the rim.
        // The words are measured at the size they are drawn at, which is a fact this code can know at build time.
        double[] words = textExtent(made);
        double needW = words[0];
        double needH = words[1];
        if (needW <= 0 || needH <= 0) return true;
        // A reading goes in a face whole: one line, its own width, nothing wrapped and nothing cut. Wrapping was tried
        // and it is not the same thing as fitting - two lines of a dial's reading still crossed the needle, and a
        // wrapped date reads as two readings. A reading that needs a second line is a band reading.
        if (readingLength(made) > 16) return false;
        return needW * 1.12 <= face.width() && needH * 1.12 <= face.height();
    }

    /** The width and height the words of a reading are drawn at, at the sizes the card draws them. */
    private double[] textExtent(Node node) {
        double[] out = {0, 0};
        collectExtent(node, out);
        return out;
    }

    private void collectExtent(Node node, double[] out) {
        String text = null;
        double size = 13;
        if (node instanceof javafx.scene.control.Labeled l && l.getText() != null && !l.getText().isBlank()) {
            text = l.getText();
            size = l.getFont() != null ? l.getFont().getSize() : 13;
            if (l.getStyle() != null) {
                java.util.regex.Matcher m = java.util.regex.Pattern.compile("-fx-font-size:\\s*(\\d+)").matcher(l.getStyle());
                if (m.find()) size = Double.parseDouble(m.group(1));
            }
            if (l.getStyleClass().contains("desktop-widget-caption")) size = 10;
        } else if (node instanceof javafx.scene.text.Text t && t.getText() != null && !t.getText().isBlank()) {
            text = t.getText();
            size = t.getFont() != null ? t.getFont().getSize() : 13;
        }
        if (text != null) {
            javafx.scene.text.Text measure = new javafx.scene.text.Text(text);
            // Measured in the font the reading is actually drawn in. Asking for a named family that this machine does
            // not have quietly measured a narrower face than the one on screen, and every reading that came out a
            // little too wide for its shape was let in: the dial's "28% (1 cores)" was drawn across its rim.
            javafx.scene.text.Font font = node instanceof javafx.scene.control.Labeled l2 && l2.getFont() != null
                    ? l2.getFont()
                    : javafx.scene.text.Font.font(javafx.scene.text.Font.getDefault().getFamily(), size);
            measure.setFont(font);
            // And never less than the room the characters themselves take at that size: a fallback face can still come
            // out narrow, and this is the floor that keeps a long reading out of a small face.
            out[0] = Math.max(out[0], Math.max(measure.getLayoutBounds().getWidth(), text.length() * size * 0.58));
            out[1] += measure.getLayoutBounds().getHeight();
        }
        if (node instanceof javafx.scene.Parent p) {
            for (Node child : p.getChildrenUnmodifiable()) collectExtent(child, out);
        }
    }

    /** How many characters a widget's reading shows, label included. */
    private int readingLength(Node node) {
        int[] total = {0};
        walkText(node, total);
        return total[0];
    }

    private void walkText(Node node, int[] total) {
        if (node instanceof javafx.scene.text.Text t) {
            total[0] += t.getText() == null ? 0 : t.getText().length();
            return;
        }
        if (node instanceof javafx.scene.control.Labeled l) {
            total[0] += l.getText() == null ? 0 : l.getText().length();
            return;
        }
        if (node instanceof javafx.scene.Parent p) {
            for (Node child : p.getChildrenUnmodifiable()) walkText(child, total);
        }
    }

    /** The widget's reading with the card taken off it, ready to be laid inside a shape. */
    private Node stripCard(Node made, ShapeLibrary.Piece shape) {
        if (made instanceof javafx.scene.layout.Region r) {
            r.setStyle("-fx-background-color: transparent; -fx-border-color: transparent; -fx-padding: 2;");
            // The reading now sits on the artwork rather than on its own card, so its ink is the theme's ink: the card
            // ink was chosen against the card, and on a dark wallpaper a dark card ink reads as nothing at all.
            repaintInk(r);
            allowWrap(r);
            // A card that was dragged on the surface remembers an offset; a reading moved into a shape starts at its
            // own place, or the remembered drag puts it back on top of the shape it was taken out of.
            r.setTranslateX(0);
            r.setTranslateY(0);
            // Every reading remembers the ink it is drawn in on the artwork, so an updater that repaints its own text
            // later - the clock ticks, the date changes - keeps it instead of restoring the card's ink.
            markInk(r, readingInk());
            // And once more after the first layout: a reading that ticks sets its own text and style on its first
            // update, which lands after this call and put the card's ink back on top of the ink chosen for the artwork.
            javafx.application.Platform.runLater(() -> repaintInk(r));
            // The card's own width is not the reading's width. A card is a fixed 252 wide whatever it holds, so a date
            // measured on the card reads as wider than every face in the library and every reading ends up outside its
            // shape with the shape empty. The card's sizing is dropped here and the reading is measured as what it is;
            // whether that fits is the shape's question, asked in readingFitsFace.
            r.setMinWidth(0);
            r.setMinHeight(0);
            r.setMaxWidth(Double.MAX_VALUE);
            r.setMaxHeight(Double.MAX_VALUE);
            // The width is the width of the words, measured at the size they are drawn at. The toolkit's preferred
            // size before styling is not that, and a card held at its pre-style width wrapped "Thu 31 December 2026"
            // onto two lines inside a bracket shape that had room for it on one.
            // The width the words ask for is the width the reading is given. Setting it here from a measurement made
            // before the stylesheet was applied was the last way a reading got cut: the number came out a little under
            // what the label needed, and the toolkit answered "34% ..." and "3.0 K...". The card now takes the width
            // its own children compute - each child asks for the whole of its own words - and nothing above it may
            // stretch or squeeze that.
            r.setPrefWidth(javafx.scene.layout.Region.USE_COMPUTED_SIZE);
            r.setMaxWidth(javafx.scene.layout.Region.USE_PREF_SIZE);

            r.setPrefHeight(javafx.scene.layout.Region.USE_COMPUTED_SIZE);
            // The reading's own surface, so the ground is drawn on the box the words occupy and not on whatever
            // wrapper the shape put around them.
            r.getProperties().put("dsx.readingRoot", Boolean.TRUE);
        }
        return made;
    }

    /** The ink for a node that may have been moved onto the artwork, where the card's own ink no longer reads. */
    private String inkOn(Node n, String cardInk) {
        Object forced = n.getProperties().get("dsx.artworkInk");
        return forced instanceof String s ? s : cardInk;
    }

    private void markInk(Node node, String colour) {
        node.getProperties().put("dsx.artworkInk", colour);
        if (node instanceof javafx.scene.control.Labeled l) {
            // The ink is held, not applied once. A reading that ticks - the clock, the date, the counters - writes its
            // own style on every update, and that write lands after the reading has been moved onto the artwork: the
            // date came out dark grey on dark green while the captions beside it were bright, because the caption never
            // ticks and the date does. Whichever code repaints the text, the ink for the surface it sits on wins.
            if (l.getProperties().putIfAbsent("dsx.inkWatch", Boolean.TRUE) == null) {
                l.styleProperty().addListener((o, was, is) -> {
                    if (Boolean.TRUE.equals(l.getProperties().get("dsx.inkBusy"))) return;
                    // Whichever ink was decided for this reading last, that is the ink it is drawn in: the fit for the
                    // artwork under it may run after the card's own ink was marked, and the newer decision wins.
                    Object decided = l.getProperties().get("dsx.artworkInk");
                    paintLabel(l, decided instanceof String want ? want : colour);
                });
            }
            // And drawn now. Holding the decision and waiting for the label to repaint itself left every caption in
            // the theme's own colour - a caption never repaints - so on theme 88 the value beside it was corrected on
            // its next tick while "CPU" and "MEDIA" stayed white on pale artwork.
            paintLabel(l, colour);
        } else if (node instanceof javafx.scene.text.Text text) {
            // A label's own glyph node carries a fill bound to the label's; only a free-standing Text can be painted,
            // and a bound one refuses the write outright.
            if (!text.fillProperty().isBound()) text.setFill(javafx.scene.paint.Color.web(colour));
        }
        if (node instanceof javafx.scene.Parent p) {
            for (Node child : p.getChildrenUnmodifiable()) markInk(child, colour);
        }
    }

    /** Draws one label in a given ink. Set, not styled: a value set by code is the one the stylesheet cannot take. */
    private static void paintLabel(javafx.scene.control.Labeled l, String ink) {
        l.getProperties().put("dsx.inkBusy", Boolean.TRUE);
        l.setTextFill(javafx.scene.paint.Color.web(ink));
        l.getProperties().put("dsx.inkBusy", null);
    }

    /** Lets a reading's words wrap, so a long one takes a second line instead of being cut or shrunk. */
    private void allowWrap(Node node) {
        if (node instanceof javafx.scene.control.Label l) {
            l.setWrapText(true);
            l.setMinWidth(0);
        }
        if (node instanceof javafx.scene.Parent p) {
            for (Node child : p.getChildrenUnmodifiable()) allowWrap(child);
        }
    }

    /**
     * The ink a reading is drawn in once it has left its card.
     *
     * <p>On its card a reading sat on a surface whose contrast had been fitted to it. In a shape it sits on the shape's
     * own surface, which is the theme's panel - and the theme's text colour is chosen against its background, not
     * against its panel. On theme 16 those two are close enough that "Thu 31 December 2026" came out dark grey on dark
     * green: present, laid out, and unreadable. The ink is fitted to the surface it is actually drawn on.
     */
    private String readingInk() {
        // The ground is the wallpaper, not the theme's panel. A reading has left its card, so the surface behind it is
        // the artwork - and the panel's colour says nothing about that: on the mint theme the panel is dark and the
        // artwork is pale, so every reading was set in white on pale mint and read as a smudge. The measured brightness
        // of the shipped wallpaper is the ground when there is one, and the theme's own background colour otherwise.
        double ground = wallpaperLuma >= 0 ? wallpaperLuma : luminance(spec.background);
        double textLuma = luminance(hexOf(Color.web(spec.text)));
        double ratio = (Math.max(textLuma, ground) + 0.05) / (Math.min(textLuma, ground) + 0.05);
        if (ratio >= 4.5) return spec.text;
        return ground > 0.55 ? "#101010" : "#F4F4F4";
    }

    /** Repaints a reading's text in the theme's own ink, for a reading that has left its card. */
    private void repaintInk(Node node) {
        String colour = readingInk();
        if (node instanceof javafx.scene.text.Text t) {
            t.setFill(javafx.scene.paint.Color.web(colour));
            return;
        }
        if (node instanceof javafx.scene.control.Labeled l) {
            l.setStyle("-fx-text-fill: " + colour + "; -fx-background-color: transparent;");
        }
        if (node instanceof javafx.scene.Parent p) {
            for (Node child : p.getChildrenUnmodifiable()) repaintInk(child);
        }
    }

    /** The ink a shape is drawn in: the theme's own colours, so a shape never looks pasted on. */
    private ShapeLibrary.Ink shapeInk() {
        return new ShapeLibrary.Ink(Color.web(spec.accent), Color.web(spec.accentAlt), Color.web(spec.panel),
                Color.web(spec.text), lightTheme);
    }

    private Node buildLayout() {
        List<DesktopThemeSpec.Widget> others = new ArrayList<>(widgetSpec.widgets);
        others.remove(DesktopThemeSpec.Widget.CLOCK);
        // Shapes are the desktop now, not an option someone has to find: the composed layout is what a fresh
        // install draws, and the old plain arrangements remain as the fallback when a theme cannot be composed.
        if (ctx.settings.getBool("desktop.shapes.enabled", true)) {
            Node composed = buildComposition(others);
            if (composed != null) return composed;
        }

        switch (widgetSpec.layout) {
            case EDGE_PANELS -> {
                java.util.List<DesktopThemeSpec.Widget> leftItems = new ArrayList<>();
                java.util.List<DesktopThemeSpec.Widget> rightItems = new ArrayList<>();
                for (int i = 0; i < others.size(); i++) (i % 2 == 0 ? leftItems : rightItems).add(others.get(i));
                StackPane mid = centre(clock);
                FlowPane left = column(leftItems);
                FlowPane right = column(rightItems);
                // Two fixed 518-wide columns plus the clock are wider than any pane: they take a share of the width.
                for (FlowPane side : new FlowPane[]{left, right}) {
                    side.setMinWidth(0);
                    // column() binds the panel to a share of the width; an edge panel takes a smaller share, so the
                    // binding it came with is released first rather than set through a bound property.
                    side.prefWidthProperty().unbind();
                    side.prefWrapLengthProperty().unbind();
                    side.setPrefWidth(0);
                    side.setMaxWidth(Double.MAX_VALUE);
                    side.prefWidthProperty().bind(widthProperty().multiply(0.30));
                    side.prefWrapLengthProperty().bind(widthProperty().multiply(0.30));
                    HBox.setHgrow(side, Priority.ALWAYS);
                }
                HBox row = new HBox(14, left, mid, right);
                HBox.setHgrow(row, Priority.ALWAYS);
                HBox.setHgrow(mid, Priority.ALWAYS);
                return row;
            }
            case TOP_BAR_CLUSTER -> {
                FlowPane bar = new FlowPane(10, 10);
                for (DesktopThemeSpec.Widget w : others) bar.getChildren().add(tile(w));
                VBox box = new VBox(14, bar, centre(clock));
                VBox.setVgrow(box, Priority.ALWAYS);
                return box;
            }
            case LEFT_COLUMN -> {
                FlowPane col = column(others);
                col.prefWrapLengthProperty().unbind();
                col.setPrefWrapLength(250);
                HBox row = new HBox(14, col, centre(clock));
                HBox.setHgrow(col, Priority.NEVER);
                HBox.setHgrow(row, Priority.ALWAYS);
                return row;
            }
            case CENTER_ORBIT, RING_AROUND_CLOCK -> {
                GridPane grid = new GridPane();
                grid.setHgap(12);
                grid.setVgap(12);
                int slots = 8;
                int[][] positions = {{0, 0}, {2, 0}, {0, 1}, {2, 1}, {0, 2}, {2, 2}, {1, 0}, {1, 2}};
                for (int i = 0; i < Math.min(slots, others.size()); i++) {
                    grid.add(tile(others.get(i)), positions[i][0], positions[i][1]);
                }
                grid.add(centre(clock), 1, 1);
                for (int i = 0; i < 3; i++) {
                    ColumnConstraints c = new ColumnConstraints();
                    c.setPercentWidth(100.0 / 3);
                    grid.getColumnConstraints().add(c);
                }
                // Percentage columns do not constrain the grid itself: without this the grid sized to its widest child
                // and the right-hand cards were laid out past the pane's edge.
                grid.setMinWidth(0);
                grid.setPrefWidth(0);
                grid.setMaxWidth(Double.MAX_VALUE);
                return grid;
            }
            case CORNER_CLUSTER -> {
                java.util.List<DesktopThemeSpec.Widget> firstHalf = new ArrayList<>();
                java.util.List<DesktopThemeSpec.Widget> secondHalf = new ArrayList<>();
                for (int i = 0; i < others.size(); i++) {
                    (i < others.size() / 2 + others.size() % 2 ? firstHalf : secondHalf).add(others.get(i));
                }
                // corners, not a stack: one column anchored top-left, one bottom-right, the clock between them
                FlowPane topLeft = column(firstHalf);
                topLeft.prefWrapLengthProperty().unbind();
                topLeft.setPrefWrapLength(250);
                topLeft.setAlignment(Pos.TOP_LEFT);
                FlowPane bottomRight = column(secondHalf);
                bottomRight.prefWrapLengthProperty().unbind();
                bottomRight.setPrefWrapLength(250);
                bottomRight.setAlignment(Pos.BOTTOM_RIGHT);
                VBox leftSide = new VBox(topLeft);
                VBox.setVgrow(topLeft, Priority.ALWAYS);
                VBox rightSide = new VBox(bottomRight);
                rightSide.setAlignment(Pos.BOTTOM_RIGHT);
                VBox.setVgrow(bottomRight, Priority.ALWAYS);
                HBox row = new HBox(16, leftSide, centre(clock), rightSide);
                HBox.setHgrow(leftSide, Priority.ALWAYS);
                HBox.setHgrow(rightSide, Priority.ALWAYS);
                return row;
            }
            case GRID_PANELS -> {
                FlowPane grid = new FlowPane(10, 10);
                grid.setPrefWrapLength(760);
                for (DesktopThemeSpec.Widget w : others) grid.getChildren().add(tile(w));
                VBox box = new VBox(14, centre(clock), grid);
                VBox.setVgrow(grid, Priority.ALWAYS);
                return box;
            }
            case TWO_PANEL -> {
                FlowPane right = column(others);
                HBox row = new HBox(16, centre(clock), right);
                HBox.setHgrow(right, Priority.ALWAYS);
                return row;
            }
            case BOTTOM_STRIP -> {
                // A FlowPane kept the tiles at their preferred width, so a four-widget strip was wider than the pane
                // and the leftmost tile was clipped by the card's edge. The tiles share the row now and never exceed it.
                HBox strip = new HBox(10);
                for (DesktopThemeSpec.Widget w : others) {
                    Node t = tile(w);
                    if (t instanceof javafx.scene.layout.Region r) {
                        // A tile's computed minimum was its preferred width, so the row overflowed the pane by a few
                        // pixels at each end instead of sharing the width: the minimum has to be released as well.
                        r.setMinWidth(0);
                        r.setPrefWidth(0);
                        r.setMaxWidth(Double.MAX_VALUE);
                        HBox.setHgrow(r, Priority.ALWAYS);
                    }
                    strip.getChildren().add(t);
                }
                strip.setFillHeight(true);
                VBox box = new VBox(14, centre(clock), strip);
                VBox.setVgrow(box, Priority.ALWAYS);
                return box;
            }
            case DASHBOARD_SPLIT, ASYMMETRIC, SIDE_RAIL -> {
                VBox left = new VBox(12, centre(clock));
                // The clock's box carried a minimum as wide as its face plus padding, so the row could not shrink and
                // the right-hand column was pushed past the window edge at 1000px, clipping the top card's caption.
                left.setMinWidth(0);
                left.setAlignment(Pos.CENTER);
                VBox.setVgrow(left, Priority.ALWAYS);
                FlowPane right = column(others);
                right.setAlignment(Pos.TOP_RIGHT);
                HBox row = new HBox(16, left, right);
                HBox.setHgrow(left, Priority.ALWAYS);
                return row;
            }
        }
        return centre(clock);
    }

    /** A column of widgets that wraps two across, so a side panel reads as a panel and not as a list of bands. */
    private FlowPane column(java.util.List<DesktopThemeSpec.Widget> items) {
        FlowPane pane = new FlowPane(10, 10);
        // Two cards across at a comfortable width, and narrower than that when the window is: a fixed 518 next to a
        // 300px clock was wider than the pane on a 1000px window, the row overflowed and the left-hand card slid out
        // of the pane, where its caption was clipped to "EATHER" and measured 1.17:1. A share of the width that never
        // goes below one card means the panel wraps instead of leaving the pane.
        pane.setMinWidth(0);
        pane.setPrefWidth(0);
        pane.setMaxWidth(Double.MAX_VALUE);
        javafx.beans.binding.DoubleBinding share = javafx.beans.binding.Bindings.createDoubleBinding(
                () -> Math.max(252, Math.min(518, widthProperty().get() * 0.24)), widthProperty());
        pane.prefWidthProperty().bind(share);
        pane.prefWrapLengthProperty().bind(share);
        for (DesktopThemeSpec.Widget w : items) pane.getChildren().add(tile(w));
        return pane;
    }

    /**
     * Scenes whose wallpaper carries dense line work or small bright shapes. A card over one of these needs a denser
     * fill, or the figures sit on top of the pattern: this is a class of scene, not a list of themes to patch.
     */
    private boolean busyWallpaper() {
        return switch (spec.scene) {
            case TELEMETRY_WALL, DIAGNOSTIC_WALL, GLITCH_BANDS, SCHEMATIC, GRID_FLOOR, NETWORK_NODES,
                 CIRCUIT_TRACES, GEOMETRIC_LINES, SPEED_LINES, PIXEL_ART, CITY_NEON_DENSE, ARENA_STAGE, LAB_GRID,
                 GEOMETRIC_RINGS, CRYSTAL, GLASS_LAYERS, GLASS_PRISM,
                 MARBLE_VEINS, OPTICAL_ART, LOW_POLY, PIXEL_FUSION, SPECTRUM_PANELS,
                 SIGNATURE_X, DARK_MATTER, ELEMENTAL_QUADRANTS, LIBRARY_SHELVES, IRON_STRUCTURE,
                 UNDERWATER_GLASS, EMBERFALL, GOTHIC_CATHEDRAL, FLOATING_ISLANDS, SOLAR_FLARE,
                 ANCIENT_FUTURE, DIMENSION_PORTALS, ETERNAL_NEXUS,
                 VERTICAL_CITY, QUANTUM_LAB, OBSERVATORY_DOME, MOLECULAR_LATTICE,
                 COCKPIT_INSTRUMENTS, RAILWAY_PLATFORM, ENGINE_MECHANISM -> true;
            default -> false;
        };
    }

    private StackPane centre(Node clockNode) {
        Node shown = clockNode;
        if (clockNode == clock) {
            // The clock can sit on the theme's own artwork, and a theme whose clock cannot be read has failed at its
            // one job. This is a surface the clock reads against, not a card: no corner radius, no border, and it runs
            // the width of the pane. Its weight is decided per theme by fitClockScrim once the ground is measured.
            if (clockPlate == null) {
                clockPlate = new StackPane(clock);
                clockPlate.setPadding(new Insets(14, 26, 14, 26));
                clockPlate.setMaxWidth(Double.MAX_VALUE);
                clockPlate.setStyle("-fx-background-color: " + rgba(spec.background, 0.35) + ";");
            }
                clockPlate.setMinWidth(0);
            shown = clockPlate;
        }
        StackPane pane = new StackPane(shown);
        pane.setMinWidth(0);
        pane.setAlignment(Pos.CENTER);
        pane.setMinHeight(240);
        return pane;
    }

    /** The accent an element draws with: the owner's combination if it sets one, otherwise the theme's. */
    private String accentOf(String element) {
        if (elementThemes == null) return spec.accent;
        return elementThemes.accentFor(element, spec.accent);
    }

    /** The theme as one element sees it, with the owner's colour for that element in place of the theme's. */
    private DesktopThemeSpec themed(String element) {
        if (elementThemes == null) return spec;
        return elementThemes.specFor(element, spec);
    }

    // ------------------------------------------------------------------ widgets

    /**
     * A widget card that can share the width it is given. Each tile used to carry a fixed preferred width, which in a
     * three-column grid or a two-column row made the row wider than the pane and pushed the last card past its edge.
     */
    private Node tile(DesktopThemeSpec.Widget w) {
        Node made = tileRaw(w);
        wireWidget(made, w);
        if (made.isVisible()) widgetNodes.add(made);
        if (w == DesktopThemeSpec.Widget.MEDIA) mediaTile = made;
        // A shaped tile keeps the size its shape asks for: stretching it is what turned every shape back into a
        // rectangle the first time this was wired.
        if (made instanceof ShapeLibrary.Shaped) return made;
        if (made instanceof javafx.scene.layout.Region r) {
            r.setMinWidth(0);
            if (r.getPrefWidth() <= 0) r.setPrefWidth(240);
            r.setMaxWidth(Double.MAX_VALUE);
        }
        return made;
    }

    private Node tileRaw(DesktopThemeSpec.Widget w) {
        if ("true".equals(ctx.settings.getString(widgetKey(w) + ".hidden", "false"))) {
            // A widget the user hid on the desktop stays hidden on the next launch, and the others take the space.
            javafx.scene.layout.Pane none = new javafx.scene.layout.Pane();
            none.setVisible(false);
            none.setManaged(false);
            return none;
        }
        if (!hasReading(w)) {
            // A widget for a reading this machine does not have is not drawn at all: no empty frame, no caption
            // explaining the absence. The theme's other widgets take the space.
            javafx.scene.layout.Pane none = new javafx.scene.layout.Pane();
            none.setVisible(false);
            none.setManaged(false);
            return none;
        }
        Node node = tileBody(w);
        applyCardInk(node);
        return node;
    }

    /** Whether the reading behind a widget exists on this machine right now. */
    private boolean hasReading(DesktopThemeSpec.Widget w) {
        Snapshot s = latest;
        return switch (w) {
            case TEMPERATURE -> s != null && s.cpuTemp != null;
            case GPU -> s != null && s.gpuName != null && !s.gpuName.isBlank();
            case WEATHER, SUN_POSITION -> weather.read().available;
            default -> true;
        };
    }

    /**
     * Every card body label on a light theme gets the dark card ink: this is the class of cards, not one widget.
     * Runs after the card is built so the TASKS/CALENDAR/NOTES bodies are covered without touching the caption.
     */
    private void applyCardInk(Node node) {
        if (!lightTheme) return;
        if (node instanceof Label l && l.getStyleClass().contains("metric-note")) {
            l.setStyle(l.getStyle() + " -fx-text-fill: " + rgba(cardInk, 0.94) + ";");
        }
        if (node instanceof Parent p) {
            for (Node child : p.getChildrenUnmodifiable()) applyCardInk(child);
        }
    }

    private Node tileBody(DesktopThemeSpec.Widget w) {
        VBox box = new VBox(6);
        box.getStyleClass().add("desktop-widget");
        // on a light theme a card mixed from the background disappears into the wallpaper, so it is a white panel
        // with an edge instead: the card has to be visible as a card before anything on it can be read
        // The card's fill is fitted the same way the clock's surface is: blend the panel over the brightest part of
        // the wallpaper behind it until the caption's own ink clears 4.5:1, and use that. A fixed 0.66 fill left the
        // caption at 3.8:1 on artwork with bright figures behind the card.
        String cardSurfaceForInk = lightTheme ? "#FFFFFF" : spec.panel;
        // The gate needs 5.5:1, so an accent that only clears the 4.5:1 floor is not readable enough to be a caption.
        // Weighing it at the floor the gate actually applies is what keeps blocks 97-112's captions out of the
        // failure list instead of tuning each theme's accent by hand.
        // Headroom over the gate's 5.5:1, because the caption is the accent at 95% alpha over a card whose fill is
        // itself blended with the wallpaper: weighing the raw accent against the panel alone measured 4.97:1 on
        // theme 108 while the test said it cleared 5.5.
        boolean accentClears = contrast(Color.web(spec.accent), Color.web(cardSurfaceForInk)) >= 6.2;
        String captionInk;
        if (accentClears) {
            // Fit the accent itself, towards the side the surface is not, until it clears 9:1 against that surface.
            // The caption is drawn at 95% alpha over a card whose fill is blended with the wallpaper behind it, so a
            // guard that stopped at the floor still measured 5.25:1 on theme 130 while the test said 6.2.
            boolean lightSurface = luminance(cardSurfaceForInk) > 0.50;
            Color target = lightSurface ? Color.BLACK : Color.web(spec.text);
            Color fitted = Color.web(spec.accent);
            for (double t = 0.0; t <= 0.9001; t += 0.05) {
                fitted = Color.web(spec.accent).interpolate(target, t);
                if (contrast(fitted, Color.web(cardSurfaceForInk)) >= 10.0) break;
            }
            captionInk = rgba(hexOf(fitted), 0.95);
        } else {
            // The fallback was a fixed 35% shade, which on theme 259's mid-tone background drew a grey caption at
            // 5.40:1 on white. It is fitted to the same 10:1 the accent path uses, so both branches carry headroom.
            captionInk = luminance(cardSurfaceForInk) > 0.50 ? fitShade(spec.background, 10.0) : spec.text;
        }
        double fill = lightTheme ? (busyWallpaper() ? 0.97 : 0.94) : (busyWallpaper() ? 0.93 : 0.66);
        double brightest = wallpaperImage != null
                ? lumaPercentile(wallpaperImage, 0.5, 0.5, 0.5, 0.5, 0.98) : -1;
        if (!lightTheme) fill = Math.max(fill, 0.97); // a card whose own surface is not almost solid cannot hold
                                                      // readable small text over artwork with bright figures in it
        if (!lightTheme && brightest > 0) {
            Color ink = Color.web(captionInk);
            for (double a = fill; a <= 1.0; a += 0.02) {
                fill = Math.min(1.0, a);
                if (contrast(ink, Color.gray(brightest).interpolate(Color.web(spec.panel), fill)) >= 7.0) break;
            }
        }
        box.setStyle("-fx-background-color: " + (lightTheme ? rgba("#FFFFFF", fill) : rgba(spec.panel, fill)) + ";"
                + "-fx-background-radius: 14;"
                + "-fx-border-color: " + (lightTheme ? rgba(spec.text, 0.16) : rgba(spec.accent, 0.20)) + ";"
                + "-fx-border-radius: 14;");
        box.setPadding(new Insets(12, 14, 12, 14));
        box.setMinWidth(252);
        box.setPrefWidth(252);
        box.setMaxWidth(252);
        box.setMaxHeight(javafx.scene.layout.Region.USE_PREF_SIZE);
        // A card whose caption would be empty draws no caption at all: an empty label is an invisible box that a
        // contrast measurement cannot tell from unreadable text.
        Label caption = new Label(label(w));
        caption.setVisible(!label(w).isBlank());
        caption.setManaged(!label(w).isBlank());
        caption.getStyleClass().add("desktop-widget-caption");
        caption.setStyle("-fx-text-fill: " + captionInk + "; -fx-font-size: 10px;");
        Label value = new Label("...");
        value.getStyleClass().add("desktop-widget-value");
        value.setStyle("-fx-text-fill: " + cardInk + ";");
        value.setWrapText(true);
        // a metric that breaks mid-number is unreadable: shrink the type before letting it wrap
        // A reading that has left its card is drawn on the artwork, and the ink is set for that surface. This listener
        // runs after every text change - the date and the clock tick, so it runs after the strip - and it used to put
        // the card's ink back, which is why a date laid into a shape came out dark grey on dark green.
        value.textProperty().addListener((o, was, is) -> value.setStyle("-fx-text-fill: "
                + inkOn(value, cardInk) + ";"
                + "-fx-font-size: " + (is != null && is.length() > 22 ? 12 : is != null && is.length() > 16 ? 14 : 16) + "px;"));

        switch (w) {
            case MEDIA -> {
                mediaLabels.put("title", value);
                // The track's own length and how far into it the player is. Both come from the player; a player that
                // reports no length says so in words and the bar stays away rather than showing a made-up position.
                Label progress = new Label("");
                progress.getStyleClass().add("metric-note");
                progress.setStyle("-fx-text-fill: " + rgba(cardInk, 0.88) + "; -fx-font-size: 11px;");
                progress.setWrapText(true);
                mediaLabels.put("progress", progress);
                ProgressBar track = new ProgressBar(0);
                track.setMaxWidth(Double.MAX_VALUE);
                track.setMinHeight(6);
                track.setPrefHeight(6);
                track.setStyle("-fx-accent: " + accentOf(ElementTheme.MEDIA) + "; -fx-control-inner-background: " + rgba(spec.background, 0.55) + ";");
                track.setVisible(false);
                track.setManaged(false);
                // The toolkit's own bar paints its fill from a gradient that reads as a hairline on a dark card, so the
                // two parts are given the theme's colours once the control has built them.
                javafx.application.Platform.runLater(() -> {
                    javafx.scene.Node barFill = track.lookup(".bar");
                    if (barFill != null) barFill.setStyle("-fx-background-color: " + accentOf(ElementTheme.MEDIA) + "; -fx-background-radius: 3;"
                            + " -fx-background-insets: 0; -fx-padding: 3;");
                    javafx.scene.Node barGroove = track.lookup(".track");
                    if (barGroove != null) barGroove.setStyle("-fx-background-color: " + rgba(spec.background, 0.70) + ";"
                            + " -fx-background-radius: 3; -fx-background-insets: 0;");
                });
                mediaBars.put("progress", track);
                Label note = new Label("");
                note.getStyleClass().add("metric-note");
                note.setStyle("-fx-text-fill: " + rgba(cardInk, 0.88) + "; -fx-font-size: 11px;");
                note.setWrapText(true);
                note.setVisible(false);
                note.setManaged(false);
                mediaLabels.put("note", note);
                box.getChildren().addAll(caption, value, progress, track, mediaControls(), spectrumNode(), note);
                liveUpdaters.add(this::updateMedia);
            }
            case NOTES -> {
                TextArea notes = new TextArea(ctx.settings.getString("desktop.notes", ""));
                notes.setStyle("-fx-control-inner-background: " + (lightTheme ? "#FFFFFF" : shadeHex(spec.panel, 0.92)) + ";"
                        + "-fx-text-fill: " + cardInk + "; -fx-highlight-fill: " + rgba(spec.accent, 0.35) + ";"
                        + "-fx-background-color: " + (lightTheme ? "#FFFFFF" : shadeHex(spec.panel, 0.92)) + ";"
                        + "-fx-border-color: " + (lightTheme ? rgba(cardInk, 0.28) : rgba(spec.background, 0.18)) + "; -fx-border-radius: 6;");
                notes.setPromptText(T.t("No note yet"));
                notes.setPrefRowCount(3);
                notes.setWrapText(true);
                notes.focusedProperty().addListener((o, was, is) -> {
                    if (!is) {
                        ctx.settings.set("desktop.notes", notes.getText());
                        ctx.settings.save();
                    }
                });
                box.getChildren().addAll(caption, notes);
                // the text area paints its own viewport, which keeps the toolkit's default surface unless it is
                // cleared, so a themed notes card showed a bare blue block instead of a field
                javafx.application.Platform.runLater(() -> {
                    javafx.scene.Node inner = notes.lookup(".content");
                    if (inner != null) inner.setStyle("-fx-background-color: transparent;");
                });
                return box;
            }
            case TASKS -> {
                VBox list = new VBox(4);
                TextField add = new TextField();
                add.setPromptText(T.t("Add a task"));
                add.setStyle("-fx-control-inner-background: " + (lightTheme ? "#FFFFFF" : shadeHex(spec.panel, 0.92)) + ";"
                        + "-fx-text-fill: " + (lightTheme ? cardInk : ink) + "; -fx-prompt-text-fill: " + rgba(cardInk, 0.55) + ";"
                        + "-fx-background-color: " + (lightTheme ? "#FFFFFF" : shadeHex(spec.panel, 0.92)) + ";"
                        + "-fx-border-color: " + (lightTheme ? rgba(cardInk, 0.30) : rgba(spec.background, 0.20)) + "; -fx-border-radius: 6;");
                Runnable refresh = () -> {
                    list.getChildren().clear();
                    for (String task : tasks()) {
                        Label l = new Label("- " + task);
                        l.setWrapText(true);
                        l.getStyleClass().add("metric-note");
                        l.setStyle("-fx-text-fill: " + rgba(cardInk, 0.94) + ";");
                        list.getChildren().add(l);
                    }
                    if (list.getChildren().isEmpty()) {
                        Label none = new Label(T.t("No tasks yet."));
                        none.getStyleClass().add("metric-note");
                        none.setStyle("-fx-text-fill: " + rgba(cardInk, 0.94) + ";");
                        list.getChildren().add(none);
                    }
                };
                add.setOnAction(e -> {
                    String text = add.getText() == null ? "" : add.getText().trim();
                    if (text.isEmpty()) return;
                    List<String> all = tasks();
                    all.add(text);
                    saveTasks(all);
                    add.clear();
                    refresh.run();
                });
                refresh.run();
                box.getChildren().addAll(caption, list, add);
                return box;
            }
            case CALENDAR -> {
                GridPane grid = new GridPane();
                grid.setHgap(6);
                grid.setVgap(4);
                // The first day's number used to be the accent unconditionally, which on theme 86 drew a pale blue
                // 163,181,198 on white: 2.08:1 measured. An accent is decoration until it clears the floor as text,
                // so it is weighed against the card's own ground and falls back to the card ink when it does not.
                // The ground is the card the number is actually drawn on, not a guess from the theme background:
                // theme 146 has a dark background with light cards, so weighing the accent against the panel said
                // it cleared 6.2:1 while it rendered pale blue on white at 1.43:1.
                Color numGround = lightTheme ? Color.WHITE : Color.web(spec.panel);
                String accentNumInk = contrast(Color.web(spec.accent), numGround) >= 6.2
                        ? rgba(spec.accent, 0.95) : cardInk;
                LocalDate today = LocalDate.now();
                for (int i = 0; i < 7; i++) {
                    LocalDate d = today.plusDays(i);
                    Label day = new Label(d.getDayOfWeek().getDisplayName(java.time.format.TextStyle.SHORT, com.dsx.i18n.I18n.rtl() ? Locale.forLanguageTag("ar-EG") : Locale.getDefault()));
                    day.getStyleClass().add("metric-note");
                    day.setStyle("-fx-text-fill: " + rgba(cardSoftInk, 0.85) + ";");
                    Label num = new Label(String.valueOf(d.getDayOfMonth()));
                    num.getStyleClass().add(i == 0 ? "desktop-widget-value" : "metric-note");
                    num.setStyle("-fx-text-fill: " + (i == 0 ? accentNumInk : rgba(cardSoftInk, 0.90)) + ";");
                    grid.add(day, 0, i);
                    grid.add(num, 1, i);
                }
                box.getChildren().addAll(caption, grid);
                liveUpdaters.add(() -> { });
                return box;
            }
            case MOON_PHASE -> {
                box.getChildren().addAll(caption, value);
                liveUpdaters.add(() -> {
                    double p = ClockFace.moonPhase(LocalDate.now());
                    value.setText(Math.round(p * 100) + "% " + T.t("lit") + "  " + LocalDate.now().format(dateFormat()));
                });
                return box;
            }
            case STAR_MAP -> {
                box.getChildren().addAll(caption, value);
                liveUpdaters.add(() -> {
                    double lst = localSiderealHours();
                    value.setText(String.format(Locale.ROOT, "%.2f h %s", lst, T.t("local sidereal time"))
                            + "\n" + T.t("No star catalogue is included in this build, so no sky map is drawn."));
                });
                return box;
            }
            case SUN_POSITION -> {
                box.getChildren().addAll(caption, value);
                liveUpdaters.add(() -> {
                    WeatherService.Reading r = weather.read();
                    if (!r.available) {
                        value.setText(r.reason);
                    } else {
                        value.setText(T.t("Sunrise") + " " + r.sunrise + "   " + T.t("Sunset") + " " + r.sunset);
                    }
                });
                return box;
            }
            case WEATHER -> {
                box.getChildren().addAll(caption, value);
                liveUpdaters.add(() -> value.setText(T.t(weather.read().describe())));
                return box;
            }
            case QUICK_INFO -> {
                box.getChildren().addAll(caption, value);
                liveUpdaters.add(() -> {
                    Snapshot s = latest;
                    String up = s == null ? T.t("Not available") : (s.uptimeSec > 0 ? s.uptimeSec / 3600 + "h" : T.t("Not available"));
                    value.setText(T.t("Uptime") + " " + up + "\n" + T.t("Processes") + " "
                            + (s == null || s.processCount <= 0 ? T.t("Not available") : String.valueOf(s.processCount))
                            + "\n" + T.t("Media") + " " + (now.available ? now.describe() : T.t("No session")));
                });
                return box;
            }
            default -> {
                box.getChildren().addAll(caption, value);
                liveUpdaters.add(() -> value.setText(metricText(w)));
                return box;
            }
        }
        return box;
    }

    private Node mediaControls() {
        String mediaAccent = accentOf(ElementTheme.MEDIA);
        Button prev = new Button("\u23EE");
        Button play = new Button(now.playGlyph());
        Button next = new Button("\u23ED");
        for (Button b : new Button[]{prev, play, next}) {
            // Not the shared ghost button: its text colour is a stylesheet lookup that does not resolve inside this
            // scene, which left dark glyphs on a dark card. These carry the card's own ink and a visible surface.
            b.setStyle("-fx-background-color: " + rgba(mediaAccent, 0.18) + ";"
                    + "-fx-text-fill: " + cardInk + ";"
                    + "-fx-background-radius: 9; -fx-border-radius: 9;"
                    + "-fx-border-color: " + rgba(mediaAccent, 0.34) + ";"
                    + "-fx-font-size: 12px; -fx-padding: 4 10 4 10;");
            b.setMinWidth(38);
            // With no player on the machine these would be controls that change nothing, so they are not offered.
            b.setDisable(!now.available);
            mediaButtons.add(b);
        }
        mediaPlay = play;
        prev.setOnAction(e -> mediaCommand(media::previous));
        play.setOnAction(e -> mediaCommand(media::playPause));
        next.setOnAction(e -> mediaCommand(media::next));
        HBox row = new HBox(6, prev, play, next);
        row.setAlignment(Pos.CENTER_LEFT);
        return row;
    }

    /**
     * Sends the player a command and then asks it what it did, so the card shows the player's own state rather than
     * the state the click hoped for. A player that refuses the command says so on the card.
     */
    private void mediaCommand(java.util.function.BooleanSupplier command) {
        worker.execute(() -> {
            boolean accepted = command.getAsBoolean();
            now = media.snapshot();
            Platform.runLater(() -> {
                updateMedia();
                Label note = mediaLabels.get("note");
                if (note != null) {
                    note.setText(accepted ? "" : T.t("The player did not accept that command."));
                    note.setVisible(!accepted);
                    note.setManaged(!accepted);
                }
            });
        });
    }

    private Node spectrumNode() {
        spectrum = new SpectrumView(vizSpec, 220, 54);
        return spectrum;
    }

    private void updateMedia() {
        Label title = mediaLabels.get("title");
        if (title != null) title.setText(T.t(now.describe()));
        Label progress = mediaLabels.get("progress");
        if (progress != null) progress.setText(T.t(now.progress()));
        ProgressBar bar = mediaBars.get("progress");
        if (bar != null) {
            double through = now.fraction();
            bar.setVisible(through >= 0);
            bar.setManaged(through >= 0);
            if (through >= 0) bar.setProgress(through);
        }
        for (Button b : mediaButtons) b.setDisable(!now.available);
        if (mediaPlay != null) mediaPlay.setText(now.playGlyph());
        if (spectrum != null) {
            // The visualiser only exists where there is audio to draw: with nothing captured it is not a flat line
            // sitting in the middle of the card, it is absent, the same way a widget for a missing reading is.
            boolean audio = now.available && now.playing && bands != null;
            // Measured here, on the view that is about to draw, and over its own box: the media card is built and
            // rebuilt after the readings were fitted, so a measurement taken at layout time could belong to a view
            // that is no longer on screen - and the mean of the whole card hid the bright patch the bars cross.
            if (composed != null && wallpaperImage != null && spectrum.getScene() != null) {
                javafx.geometry.Bounds own = composed.sceneToLocal(spectrum.localToScene(spectrum.getBoundsInLocal()));
                double cw = composed.getWidth(), ch = composed.getHeight();
                if (cw > 0 && ch > 0) {
                    double[] under = groundStats(wallpaperImage, own, cw, ch);
                    if (under != null) spectrum.fitTo(under[0], under[1], under[2]);
                }
            }
            spectrum.update(audio ? bands : null);
            spectrum.setVisible(audio);
            spectrum.setManaged(audio);
        }
    }

    private void refreshMediaSoon() {
        worker.execute(() -> {
            now = media.snapshot();
            Platform.runLater(this::updateMedia);
        });
    }

    private String metricText(DesktopThemeSpec.Widget w) {
        Snapshot s = latest;
        // the date and the clock are the system's, not a sample: they must never wait for one
        if (w == DesktopThemeSpec.Widget.DATE) return LocalDate.now().format(dateFormat());
        if (w == DesktopThemeSpec.Widget.CLOCK) return LocalTime.now().format(SHORT);
        if (s == null) return T.t("Not available");
        return switch (w) {
            case DATE -> LocalDate.now().format(dateFormat());
            case CPU -> s.cpuLoad < 0 ? T.t("Not available") : Math.round(s.cpuLoad) + "%  (" + T.count(s.cores, "{0} core", "{0} cores") + ")";
            case RAM -> s.ramTotal <= 0 ? T.t("Not available")
                    : Math.round(s.ramUsedPct()) + "%  " + gb(s.ramUsed()) + " / " + gb(s.ramTotal);
            // No readable volume means no storage reading. The alternative - printing a figure that is not this
            // machine's storage - is a number he would have to catch and correct, which is worse than no number.
            case STORAGE -> s.diskTotal <= 0 ? null : gb(s.diskUsable) + " " + T.t("free");
            case NETWORK -> s.netRxPerSec < 0 && s.netTxPerSec < 0 ? T.t("Not available")
                    : rate(s.netRxPerSec) + " \u2193  " + rate(s.netTxPerSec) + " \u2191";
            case TEMPERATURE -> s.cpuTemp == null ? T.t("Not available") : Math.round(s.cpuTemp) + "\u00B0C";
            case GPU -> s.gpuName == null || s.gpuName.isBlank() ? T.t("Not available")
                    : s.gpuName + (s.gpuVram > 0 ? "  " + gb(s.gpuVram) : "");
            case CLOCK -> LocalTime.now().format(SHORT);
            default -> T.t("Not available");
        };
    }

    private static String label(DesktopThemeSpec.Widget w) {
        // Card titles go through the translation table: an Arabic-interface theme that still labels its cards
        // "TASKS" and "WEATHER" in English is not an Arabic-interface theme.
        return switch (w) {
            case CLOCK -> T.t("CLOCK");
            case DATE -> T.t("DATE");
            case WEATHER -> T.t("WEATHER");
            case CALENDAR -> T.t("CALENDAR");
            case TASKS -> T.t("TASKS");
            case NOTES -> T.t("NOTES");
            case CPU -> T.t("CPU");
            case GPU -> T.t("GPU");
            case RAM -> T.t("MEMORY");
            case STORAGE -> T.t("STORAGE");
            case NETWORK -> T.t("NETWORK");
            case TEMPERATURE -> T.t("TEMPERATURE");
            case MEDIA -> T.t("MEDIA");
            case MOON_PHASE -> T.t("MOON");
            case STAR_MAP -> T.t("SKY");
            case SUN_POSITION -> T.t("SUN");
            case QUICK_INFO -> T.t("QUICK INFO");
        };
    }

    /** The long date in the interface's own language, so an Arabic desktop does not print "Tue 8 December". */
    private static String dateLanguage = null;
    private static DateTimeFormatter dateFormatter = DATE;
    private static DateTimeFormatter dateFormat() {
        String code = com.dsx.i18n.I18n.code();
        if (!code.equals(dateLanguage)) {
            dateLanguage = code;
            Locale locale = "ar".equals(code) ? Locale.forLanguageTag("ar-EG") : Locale.getDefault();
            dateFormatter = DateTimeFormatter.ofPattern("EEE d MMMM yyyy", locale);
        }
        return dateFormatter;
    }

    // ------------------------------------------------------------------ dock

    // ------------------------------------------------------------------ the dock's edge

    /** Which edge the dock sits on: the person's own choice, the bottom unless they said otherwise. */
    private String dockEdge() {
        String edge = ctx.settings.getString("desktop.dock.edge", "bottom");
        if (edge == null) return "bottom";
        edge = edge.trim().toLowerCase(java.util.Locale.ROOT);
        return switch (edge) {
            case "top", "left", "right" -> edge;
            default -> "bottom";
        };
    }

    /** The container the items go into for this edge: a row at the bottom or the top, a column at the sides. */
    private javafx.scene.layout.Pane dockTarget() {
        String edge = dockEdge();
        return edge.equals("left") || edge.equals("right") ? dockColumn : dock;
    }

    /** Puts the dock on the edge the person chose. The frame is a BorderPane, so the edge is one call. */
    private void placeDock(BorderPane frame) {
        switch (dockEdge()) {
            case "top" -> frame.setTop(dock);
            case "left" -> frame.setLeft(dockColumn);
            case "right" -> frame.setRight(dockColumn);
            default -> frame.setBottom(dock);
        }
    }

    /**
     * The dock's own menu: which edge it sits on. The bar belongs to the person, so it moves when they say so and
     * stays put otherwise; before this it was fixed to the bottom by the layout with no way to change it.
     */
    private void wireDockControl(javafx.scene.layout.Pane target) {
        javafx.scene.control.ContextMenu menu = new javafx.scene.control.ContextMenu();
        record Edge(String id, String label) { }
        for (Edge e : List.of(new Edge("bottom", "\u062a\u062d\u062a"), new Edge("top", "\u0641\u0648\u0642"),
                new Edge("left", "\u0634\u0645\u0627\u0644"), new Edge("right", "\u064a\u0645\u064a\u0646"))) {
            javafx.scene.control.MenuItem item = new javafx.scene.control.MenuItem("\u0627\u0644\u0634\u0631\u064a\u0637 " + e.label());
            item.setOnAction(a -> moveDock(e.id()));
            menu.getItems().add(item);
        }
        target.setOnContextMenuRequested(e -> menu.show(target, e.getScreenX(), e.getScreenY()));
    }

    private void moveDock(String edge) {
        ctx.settings.set("desktop.dock.edge", edge);
        ctx.settings.save();
        com.dsx.core.Log.info("desktop dock: moved to the " + edge + " edge");
        setTheme(spec);
    }

    // ------------------------------------------------------------------ the text skins

    /**
     * Draws the desktop skins that ship as text files. Each one is parsed from the file, placed where it was left, and
     * follows the mouse the same way a card does; the file, not the build, decides what it shows.
     */
    private void buildTextSkins() {
        skinLayer.getChildren().clear();
        for (com.dsx.skins.SkinView old : skinViews) old.dispose();
        skinViews.clear();
        if (!ctx.settings.getBool("desktop.skins.enabled", true)) return;
        String[] shipped = {"clock", "system", "disks", "nowplaying", "minimal", "hud", "glass", "retro", "typo"};
        // A skin that has never been placed goes in a column just clear of the icon grid, and wraps into the next
        // column when the screen runs out rather than marching off the bottom of it.
        startSkinColumns();
        for (String name : shipped) {
            try {
                // The skins live on the machine, not only inside the build: the first time a skin is needed it is
                // written out from the package, and from then on the file on disk is the one that is read - so a person
                // can open it in Notepad, change a colour, and see it the next time the desktop is drawn.
                java.nio.file.Path dir = com.dsx.core.AppPaths.root().resolve("skins").resolve("desktop");
                java.nio.file.Files.createDirectories(dir);
                java.nio.file.Path file = dir.resolve(name + ".ryxskin");
                if (!java.nio.file.Files.isRegularFile(file)) {
                    try (java.io.InputStream in = DesktopExperience.class.getResourceAsStream("/skins/desktop/" + name + ".ryxskin")) {
                        if (in == null) {
                            com.dsx.core.Log.info("desktop skins: " + name + ".ryxskin is not in this build");
                            continue;
                        }
                        java.nio.file.Files.copy(in, file);
                        com.dsx.core.Log.info("desktop skins: wrote " + file + " from the package");
                    }
                }
                if (!ctx.settings.getBool("desktop.skin." + name + ".on", true)) {
                    com.dsx.core.Log.info("desktop skins: " + name + " is switched off in the skins list");
                    continue;
                }
                String text = java.nio.file.Files.readString(file, java.nio.charset.StandardCharsets.UTF_8);
                com.dsx.skins.DesktopSkin skin = com.dsx.skins.DesktopSkin.parse(text, null);
                com.dsx.skins.SkinView view = new com.dsx.skins.SkinView(skin, () -> latest, () -> now);
                String key = "desktop.skin." + name + ".pos";
                String saved = ctx.settings.getString(key, "");
                double[] place = placeDefault(skin.width, skin.height);
                double x = place[0];
                double y = place[1];
                if (saved != null && saved.contains(",")) {
                    String[] xy = saved.split(",");
                    try {
                        x = Double.parseDouble(xy[0].trim());
                        y = Double.parseDouble(xy[1].trim());
                    } catch (RuntimeException ignored) { }
                }
                view.setLayoutX(x);
                view.setLayoutY(y);
                wireSkinDrag(view, key);
                skinLayer.getChildren().add(view);
                skinViews.add(view);
                com.dsx.core.Log.info("desktop skins: " + skin.summary() + " at " + Math.round(x) + "," + Math.round(y));
            } catch (Exception e) {
                com.dsx.core.Log.warn("desktop skins: " + name + " could not be drawn: " + com.dsx.core.Log.describe(e));
            }
        }
        buildImportedSkins();
        // Two systems were drawing the same desktop: the theme's own cards, and the text skins laid over them. A person
        // who has skins on the desktop wants the skins, so the cards step aside - and a setting puts them back for
        // anyone who wants both. The dock and the wallpaper are untouched either way.
        if (!skinViews.isEmpty() && ctx.settings.getBool("desktop.skins.replaceCards", true)) {
            composition.setVisible(false);
            composition.setManaged(false);
            com.dsx.core.Log.info("desktop skins: " + skinViews.size()
                    + " skins are drawing the desktop, so the theme's own cards step aside");
        }
    }

    /**
     * Skins imported from Rainmeter packages: each one lives in its own folder with the pictures it draws, so it is
     * found by the file inside it rather than by a name this application chose.
     */
    private void buildImportedSkins() {
        java.nio.file.Path root = com.dsx.core.AppPaths.root().resolve("skins").resolve("desktop").resolve("imported");
        if (!java.nio.file.Files.isDirectory(root)) return;
        startSkinColumns();
        try (java.util.stream.Stream<java.nio.file.Path> dirs = java.nio.file.Files.list(root)) {
            for (java.nio.file.Path dir : dirs.sorted().toList()) {
                java.nio.file.Path file = dir.resolve("skin.ryxskin");
                if (!java.nio.file.Files.isRegularFile(file)) continue;
                if (!ctx.settings.getBool("desktop.skin." + dir.getFileName() + ".on", true)) continue;
                try {
                    com.dsx.skins.DesktopSkin skin = com.dsx.skins.DesktopSkin.parse(file);
                    com.dsx.skins.SkinView view = new com.dsx.skins.SkinView(skin, () -> latest, () -> now);
                    String key = "desktop.skin.imported." + dir.getFileName() + ".pos";
                    String saved = ctx.settings.getString(key, "");
                    double[] place = placeDefault(skin.width, skin.height);
                    double x = place[0];
                    double y = place[1];
                    if (saved != null && saved.contains(",")) {
                        String[] xy = saved.split(",");
                        try {
                            x = Double.parseDouble(xy[0].trim());
                            y = Double.parseDouble(xy[1].trim());
                        } catch (RuntimeException ignored) { }
                    }
                    view.setLayoutX(x);
                    view.setLayoutY(y);
                    wireSkinDrag(view, key);
                    skinLayer.getChildren().add(view);
                    skinViews.add(view);
                    com.dsx.core.Log.info("desktop skins: imported " + skin.summary());
                } catch (Exception e) {
                    com.dsx.core.Log.warn("desktop skins: imported skin in " + dir + " could not be drawn: " + com.dsx.core.Log.describe(e));
                }
            }
        } catch (Exception e) {
            com.dsx.core.Log.warn("desktop skins: the imported folder could not be read: " + com.dsx.core.Log.describe(e));
        }
    }

    /** The icon grid sits down the left edge; this is how far a skin stays clear of it. */
    private static final double ICON_COLUMN = 104;

    private void startSkinColumns() {
        skinColX = ICON_COLUMN;
        skinColY = 80;
        skinColW = 0;
    }

    /**
     * Where a skin that has never been placed goes: down the column clear of the icons, and when the screen has no room
     * left, into the next column to its right. Returns the position and moves the cursor on.
     */
    private double[] placeDefault(double width, double height) {
        double screenH = 720;
        double screenW = 1280;
        try {
            javafx.geometry.Rectangle2D b = javafx.stage.Screen.getPrimary().getVisualBounds();
            screenH = b.getHeight();
            screenW = b.getWidth();
        } catch (Throwable ignored) { }
        double bottom = screenH - 120; // the dock and the taskbar live there
        if (skinColY + height > bottom) {
            skinColX += Math.max(skinColW, width) + 16;
            skinColY = 80;
            skinColW = 0;
            if (skinColX + width > screenW - 16) {
                // the screen is full: start again over the first column rather than draw off the edge
                skinColX = ICON_COLUMN;
                skinColY = 80;
                skinColW = 0;
            }
        }
        double[] at = {skinColX, skinColY};
        skinColY += height + 16;
        skinColW = Math.max(skinColW, width);
        return at;
    }

    /** A text skin is dragged like a card, and where it is dropped is saved so it comes back there. */
    private void wireSkinDrag(javafx.scene.Node node, String key) {
        final double[] from = new double[4];
        node.setOnMousePressed(e -> {
            from[0] = e.getScreenX();
            from[1] = e.getScreenY();
            from[2] = node.getLayoutX();
            from[3] = node.getLayoutY();
        });
        node.setOnMouseDragged(e -> {
            node.setLayoutX(from[2] + (e.getScreenX() - from[0]));
            node.setLayoutY(from[3] + (e.getScreenY() - from[1]));
        });
        node.setOnMouseReleased(e -> {
            ctx.settings.set(key, Math.round(node.getLayoutX()) + "," + Math.round(node.getLayoutY()));
            ctx.settings.save();
            com.dsx.core.Log.info("desktop skins: " + key + " moved to "
                    + Math.round(node.getLayoutX()) + "," + Math.round(node.getLayoutY()));
        });
    }

    // ------------------------------------------------------------------ the clock's place

    /**
     * The theme's clock answers the mouse the way a card does: dragging moves it, the drop is saved per theme, and its
     * menu puts it back. Before this it was painted into the layout and could not be moved at all.
     */
    private void wireClockDrag(javafx.scene.Node node) {
        if (node == null) return;
        final String key = "desktop.clock." + (spec == null ? 0 : spec.number) + ".offset";
        String saved = ctx.settings.getString(key, "");
        if (saved != null && !saved.isBlank()) {
            String[] xy = saved.split(",");
            if (xy.length == 2) {
                try {
                    node.setTranslateX(Double.parseDouble(xy[0].trim()));
                    node.setTranslateY(Double.parseDouble(xy[1].trim()));
                } catch (RuntimeException ignored) { }
            }
        }
        node.setPickOnBounds(true);
        final double[] from = new double[4];
        node.setOnMousePressed(e -> {
            from[0] = e.getSceneX();
            from[1] = e.getSceneY();
            from[2] = node.getTranslateX();
            from[3] = node.getTranslateY();
        });
        node.setOnMouseDragged(e -> {
            node.setTranslateX(from[2] + (e.getSceneX() - from[0]));
            node.setTranslateY(from[3] + (e.getSceneY() - from[1]));
        });
        node.setOnMouseReleased(e -> {
            ctx.settings.set(key, node.getTranslateX() + "," + node.getTranslateY());
            ctx.settings.save();
            com.dsx.core.Log.info("desktop clock: moved to " + Math.round(node.getTranslateX()) + ","
                    + Math.round(node.getTranslateY()));
        });
        javafx.scene.control.ContextMenu menu = new javafx.scene.control.ContextMenu();
        javafx.scene.control.MenuItem home =
                new javafx.scene.control.MenuItem("\u0631\u062c\u0651\u0639 \u0627\u0644\u0633\u0627\u0639\u0629 \u0644\u0645\u0643\u0627\u0646\u0647\u0627");
        home.setOnAction(a -> {
            node.setTranslateX(0);
            node.setTranslateY(0);
            ctx.settings.set(key, "0,0");
            ctx.settings.save();
            com.dsx.core.Log.info("desktop clock: back in its place");
        });
        menu.getItems().add(home);
        node.setOnContextMenuRequested(e -> menu.show(node, e.getScreenX(), e.getScreenY()));
    }

    private void buildDock() {
        dockBoxes.clear();
        dockViews.clear();
        // The dock and its column outlive one build: a theme change or a move to another edge rebuilds the items, and
        // without this they would be added on top of the ones already there.
        dock.getChildren().clear();
        dockColumn.getChildren().clear();
        dock.getStyleClass().add("taskbar");
        dock.setAlignment(Pos.CENTER);
        dock.setPadding(new Insets(10, 16, 10, 16));
        dock.setSpacing(10);
        record Item(String glyph, String name, String view, Runnable action) { }
        // The bar is the machine's programs, not RYXO's pages: a person clicking the bar expects the program to open.
        // The pages stay one setting away (desktop.dock.mode=pages) and every one of them is still in the app's own
        // rail, so the bar doing the thing a bar does takes nothing away.
        boolean pages = "pages".equalsIgnoreCase(ctx.settings.getString("desktop.dock.mode", "apps"));
        List<Item> items;
        if (pages) {
            items = List.of(
                    new Item("\u25A3", "Dashboard", "dashboard", null),
                    new Item("\u25D0", "Themes", "themes", null),
                    new Item("\u25C8", "Skins", "skins", null),
                    new Item("\u25A4", "Desktop", "desktop", null),
                    new Item("\u25CE", "Lisa", "assistant", null),
                    new Item("\u25A6", "System", "system", null));
        } else {
            List<Item> found = new ArrayList<>();
            for (InstalledApps.App app : InstalledApps.discover()) {
                found.add(new Item(app.glyph(), app.label(), "app:" + app.id(), () -> InstalledApps.launch(app)));
            }
            if (found.isEmpty()) {
                found.add(new Item("\u25A3", "Dashboard", "dashboard", null));
            }
            items = List.copyOf(found);
        }
        boolean labels = switch (dockSpec.dock) {
            case WOODEN_LABELLED, HEAVY_RECTANGULAR, OPERATIONS_COMPACT, TRANSIT_STRIP, PRODUCTIVITY_COMPACT -> true;
            default -> false;
        };
        for (Item it : items) {
            Label glyph = new Label(it.glyph());
            glyph.getStyleClass().add("desktop-icon-glyph");
            glyph.setStyle("-fx-text-fill: " + spec.text + "; -fx-font-size: 20px;");
            VBox box = new VBox(2, glyph);
            box.getStyleClass().add("desktop-icon");
            box.setAlignment(Pos.CENTER);
            box.setPrefWidth(labels ? 96 : 62);
            box.setPrefHeight(54);
            box.setStyle("-fx-background-color: " + rgba(spec.accent, 0.10) + ";"
                    + "-fx-background-radius: 12;"
                    + "-fx-border-color: " + rgba(spec.accent, 0.16) + ";"
                    + "-fx-border-radius: 12;");
            if (labels) {
                Label text = new Label(T.t(it.name()));
                text.getStyleClass().add("desktop-icon-label");
                text.setStyle("-fx-text-fill: " + rgba(spec.text, 0.85) + "; -fx-font-size: 10px;");
                box.getChildren().add(text);
            }
            dockBoxes.add(box);
            dockViews.add(it.view());
            box.setOnMouseClicked(e -> {
                // A program item opens the program; a page item switches the page and brings the window back, because
                // switching the page alone, behind a minimised window, looked like nothing happened.
                if (it.action() != null) {
                    it.action().run();
                    return;
                }
                if (shell == null) return;
                shell.show(it.view());
                shell.bringForward();
            });
            dockTarget().getChildren().add(box);
        }
        // On the desktop layer the dock owns its band: the widget surface registers itself as the band's owner so a
        // card dragged over the dock cannot take a click that belongs to the dock, whatever level either surface is at.
        if (surface == Surface.DOCK_ONLY) {
            DockBand.install(this::dockBand, view -> {
                if (view != null && view.startsWith("app:")) {
                    String id = view.substring(4);
                    for (InstalledApps.App app : InstalledApps.discover()) {
                        if (app.id().equals(id)) {
                            InstalledApps.launch(app);
                            return;
                        }
                    }
                    return;
                }
                if (shell == null) return;
                shell.show(view);
                shell.bringForward();
            });
        }
        String dockStyle = "-fx-background-color: " + rgba(spec.panel, 0.82) + ";"
                + "-fx-background-radius: " + dockRadius() + ";"
                + (dockSpec.dock == DesktopThemeSpec.DockStyle.NEARLY_INVISIBLE || dockSpec.dock == DesktopThemeSpec.DockStyle.DISCREET_REVEAL
                ? "-fx-opacity: 0.55;" : "");
        dock.setStyle(dockStyle);
        dockColumn.setStyle(dockStyle);
        dockColumn.setAlignment(Pos.CENTER);
        dockColumn.setPadding(new Insets(10, 6, 10, 6));
        wireDockControl(dock);
        wireDockControl(dockColumn);
    }

    private double dockRadius() {
        return switch (dockSpec.dock) {
            case PILL_SOFT, FLOATING_GLASS_METAL, BOTANICAL_SOFT, SUBTLE_FLOAT, DELICATE_PINK, GLASS_GOLD,
                 GLASS_REFLECTIVE, BRIGHT_TRANSLUCENT, UNDERWATER_FLOAT, STREAMLINED_LUMINOUS, SIGNATURE_RYXO,
                 GREEN_ACCENTED, DISCREET_REVEAL -> 22;
            case HEAVY_RECTANGULAR, NARROW_ELECTRONIC, OPERATIONS_COMPACT, EDGE_RAIL, MINIMAL_LINE -> 4;
            default -> 12;
        };
    }

    // ------------------------------------------------------------------ chrome

    private void applyPalette() {
        // A surface that shares the desktop draws only what it carries. Painting the theme's own background here made the
        // merged dock-and-widgets surface an opaque panel: on theme 89 the desktop was covered from y=166 down and the
        // theme's wallpaper showed only in a strip across the top. The full surface and the background-only surface keep
        // the theme colour; an overlay surface is transparent everywhere it draws nothing.
        boolean overlay = surface != Surface.FULL && surface != Surface.BACKGROUND_ONLY;
        setStyle(overlay ? "-fx-background-color: transparent;"
                : "-fx-background-color: " + (spec == null ? "#000000" : spec.background) + ";");
        composition.setStyle("-fx-font-family: " + fontName(spec.bodyFont) + ";");
        dock.setStyle(dock.getStyle() + "-fx-border-color: " + rgba(accentOf(ElementTheme.DOCK), 0.35) + ";");
    }

    private static String fontName(String role) {
        return switch (role) {
            case "serif" -> "Serif";
            case "mono" -> "Monospaced";
            default -> "SansSerif";
        };
    }

    /**
     * Mean luma of the wallpaper in the box the clock occupies, 0..1, or -1 when there is no wallpaper image.
     * Each layout anchors the clock somewhere different, so the box moves with it: this is the wallpaper behind the
     * clock, not the wallpaper as a whole, and it is what decides the clock's ink.
     */
    private double lumaInBox(Image image, double fx0, double fy0, double halfW, double halfH) {
        if (image == null) return -1;
        javafx.scene.image.PixelReader pr = image.getPixelReader();
        if (pr == null) return -1;
        int w = (int) image.getWidth();
        int h = (int) image.getHeight();
        if (w <= 0 || h <= 0) return -1;
        double sum = 0;
        int n = 0;
        for (double fx = fx0 - halfW; fx <= fx0 + halfW; fx += 0.02) {
            for (double fy = fy0 - halfH; fy <= fy0 + halfH; fy += 0.02) {
                int x = Math.max(0, Math.min(w - 1, (int) Math.round(fx * w)));
                int y = Math.max(0, Math.min(h - 1, (int) Math.round(fy * h)));
                Color c = pr.getColor(x, y);
                sum += 0.2126 * c.getRed() + 0.7152 * c.getGreen() + 0.0722 * c.getBlue();
                n++;
            }
        }
        return n == 0 ? -1 : sum / n;
    }

    /**
     * A percentile of the wallpaper's brightness in a box, 0..1, or -1 without an image. The mean is not enough to
     * decide a scrim's weight: artwork with bright arcs over dark ground averages to a comfortable middle while the
     * ink itself lands on the bright arcs, which is exactly how theme 289 measured 3.1:1 with a mean of 0.52.
     */
    private double lumaPercentile(Image image, double fx0, double fy0, double halfW, double halfH, double q) {
        if (image == null) return -1;
        javafx.scene.image.PixelReader pr = image.getPixelReader();
        if (pr == null) return -1;
        int w = (int) image.getWidth();
        int h = (int) image.getHeight();
        if (w <= 0 || h <= 0) return -1;
        java.util.List<Double> values = new java.util.ArrayList<>();
        for (double fx = fx0 - halfW; fx <= fx0 + halfW; fx += 0.02) {
            for (double fy = fy0 - halfH; fy <= fy0 + halfH; fy += 0.02) {
                int x = Math.max(0, Math.min(w - 1, (int) Math.round(fx * w)));
                int y = Math.max(0, Math.min(h - 1, (int) Math.round(fy * h)));
                Color c = pr.getColor(x, y);
                values.add(0.2126 * c.getRed() + 0.7152 * c.getGreen() + 0.0722 * c.getBlue());
            }
        }
        if (values.isEmpty()) return -1;
        java.util.Collections.sort(values);
        int i = (int) Math.round(q * (values.size() - 1));
        return values.get(Math.max(0, Math.min(values.size() - 1, i)));
    }

    /** The layout's guess at where the clock will sit, used before the desktop is laid out. */
    private double clockBackdropLuma() {
        Image image = wallpaperImage;
        if (image == null) return -1;
        javafx.scene.image.PixelReader pr = image.getPixelReader();
        if (pr == null) return -1;
        double fx0, fy0;
        switch (widgetSpec.layout) {
            case TWO_PANEL -> { fx0 = 0.18; fy0 = 0.50; }
            case LEFT_COLUMN -> { fx0 = 0.70; fy0 = 0.50; }
            case TOP_BAR_CLUSTER -> { fx0 = 0.50; fy0 = 0.62; }
            case GRID_PANELS -> { fx0 = 0.50; fy0 = 0.30; }
            case BOTTOM_STRIP -> { fx0 = 0.50; fy0 = 0.40; }
            default -> { fx0 = 0.50; fy0 = 0.50; }
        }
        return lumaInBox(image, fx0, fy0, 0.15, 0.20);
    }

    /**
     * Once layout has placed the clock, measure the wallpaper under the clock itself and switch its ink if the
     * guess was wrong. The box-based guess cannot know where a layout actually lands the clock; this does.
     */
    private void refineClockInk() {
        // The plate's scrim owns the ink where there is a plate. In the layouts that draw the clock straight on the
        // wallpaper there is none, and the ink was then chosen from the theme's background rather than from the
        // artwork behind the clock: theme 158 is a dark theme whose wallpaper is bright, and its light ink measured
        // 1.76:1. With no plate, the wallpaper decides.
        if (clock == null || wallpaperImage == null || clockPlate != null) return;
        javafx.scene.Scene scene = getScene();
        if (scene == null || scene.getWidth() <= 0 || scene.getHeight() <= 0) return;
        javafx.geometry.Bounds b = clock.localToScene(clock.getBoundsInLocal());
        if (b.getWidth() <= 0 || b.getHeight() <= 0) return;
        // The wallpaper covers this pane, not the window: measuring the clock's position as a fraction of the scene
        // sampled a different part of the image entirely, which is why theme 287 kept dark ink on a dark ground.
        javafx.geometry.Point2D centre = sceneToLocal((b.getMinX() + b.getMaxX()) / 2,
                (b.getMinY() + b.getMaxY()) / 2);
        double fx = centre.getX() / Math.max(1, getWidth());
        double fy = centre.getY() / Math.max(1, getHeight());
        // A box wide enough to reach past the surface the digits sit on decided the wrong ink: on theme 146 the clock
        // sits on a dark navy band with bright artwork above and below it, and a 7%x9% box measured the artwork. The
        // box is tightened to the glyphs' own footprint so the ground measured is the ground the ink lands on.
        double luma = lumaInBox(wallpaperImage, fx, fy, 0.03, 0.035);
        if (luma < 0) return;
        boolean darkInk = luma > 0.48;
        if (darkInk != clockDarkInk) {
            clockDarkInk = darkInk;
            clock.setLightInk(darkInk);
            clock.render(LocalTime.now(), LocalDate.now());
        }
        // The clock is a canvas: it paints its own pixels, so the edge the labels carry never reaches it, and the
        // one reading a theme puts in the middle of the screen was the one the artwork could still swallow. On 284
        // white digits sat in a lit gold glow with nothing behind them. The canvas takes an edge of its own, in the
        // opposite of its ink and scaled to the face, so the glyphs keep a line against whatever crosses them.
        if (clock.getEffect() == null) {
            javafx.scene.effect.DropShadow edge = new javafx.scene.effect.DropShadow();
            edge.setRadius(Math.max(6, b.getHeight() * 0.035));
            edge.setSpread(0.35);
            edge.setColor(darkInk ? javafx.scene.paint.Color.rgb(255, 255, 255, 0.85)
                    : javafx.scene.paint.Color.rgb(0, 0, 0, 0.85));
            clock.setEffect(edge);
        }
    }

    /**
     * Gives the clock the lightest surface that keeps its own ink readable on the ground actually behind it: the
     * wallpaper's brightness under the clock is blended towards the theme's background until the ink clears 4.5:1,
     * and that blend becomes the surface's weight. One fixed weight either washes out a bright theme or leaves a
     * heavy card on a dark one, and the minimum that works is the only weight that is right for both.
     */
    private void fitClockScrim() {
        if (clockPlate == null || clock == null) return;
        double luma = 0.5;
        if (wallpaperImage != null) {
            javafx.geometry.Bounds b = clock.localToScene(clock.getBoundsInLocal());
            javafx.geometry.Point2D centre = sceneToLocal((b.getMinX() + b.getMaxX()) / 2,
                    (b.getMinY() + b.getMaxY()) / 2);
            // The pane shows a cropped, zoomed slice of the image, so a pane fraction is not an image fraction. The
            // viewport is the mapping between them, and skipping it measured the wrong part of the wallpaper: the
            // clock was weighed against a dark corner while bright artwork sat behind it.
            double[] at = imageFraction(centre.getX() / Math.max(1, getWidth()),
                    centre.getY() / Math.max(1, getHeight()));
            // Light ink has to clear the brightest part of the ground and dark ink the darkest, so the ground used
            // for the decision is the percentile that opposes the ink rather than the average.
            double q = clockDarkInk ? 0.01 : 0.995;
            double measured = lumaPercentile(wallpaperImage, at[0], at[1], 0.07 * at[2], 0.09 * at[3], q);
            if (measured < 0) measured = lumaInBox(wallpaperImage, at[0], at[1], 0.07 * at[2], 0.09 * at[3]);
            if (measured >= 0) luma = measured;
        }
        Color background = Color.web(spec.background);
        Color ink = clockDarkInk ? background.interpolate(Color.BLACK, 0.78) : Color.web(spec.text);
        double weight = 0.90;
        for (double a = 0.04; a <= 0.96; a += 0.02) {
            // The plate is drawn over the wallpaper at alpha a, so the ground the ink lands on is the wallpaper
            // blended towards the background by a, not the other way round. Getting that backwards chose 4 percent
            // for a theme whose artwork was bright and left the clock at 2.5:1.
            // A margin over the floor: the fit measures the ground in a box, and the ink can land on the brightest few
            // pixels of it, which measured 4.24:1 when the fit had aimed at exactly 4.5.
            if (contrast(ink, Color.gray(luma).interpolate(background, a)) >= 6.5) {
                weight = a;
                break;
            }
        }
        clockPlate.setStyle("-fx-background-color: " + rgba(spec.background, weight) + ";");
        if (Boolean.getBoolean("dsx.debug.wall")) {
            System.out.println("SCRIM theme=" + spec.number + " luma=" + luma + " weight=" + weight);
        }
    }

    /** Pane fraction to image fraction, through the wallpaper's viewport, with the zoom factors that go with it. */
    private double[] imageFraction(double paneFx, double paneFy) {
        javafx.geometry.Rectangle2D vp = wallpaperView != null ? wallpaperView.getViewport() : null;
        if (vp == null || wallpaperImage == null) return new double[]{paneFx, paneFy, 1, 1};
        double imageW = wallpaperImage.getWidth();
        double imageH = wallpaperImage.getHeight();
        if (imageW <= 0 || imageH <= 0) return new double[]{paneFx, paneFy, 1, 1};
        double fx = (vp.getMinX() + paneFx * vp.getWidth()) / imageW;
        double fy = (vp.getMinY() + paneFy * vp.getHeight()) / imageH;
        return new double[]{fx, fy, vp.getWidth() / imageW, vp.getHeight() / imageH};
    }

    /** WCAG contrast ratio between two colours. */
    private static double contrast(Color a, Color b) {
        double la = relative(a);
        double lb = relative(b);
        return (Math.max(la, lb) + 0.05) / (Math.min(la, lb) + 0.05);
    }

    private static double relative(Color c) {
        return 0.2126 * channel(c.getRed()) + 0.7152 * channel(c.getGreen()) + 0.0722 * channel(c.getBlue());
    }

    private static double channel(double v) {
        return v <= 0.04045 ? v / 12.92 : Math.pow((v + 0.055) / 1.055, 2.4);
    }

    private void applyWallpaper() {
        // A video wallpaper, when one is chosen, is the wallpaper: the layer holds the playing clip instead of a still.
        String video = (surface == Surface.OVERLAY_ONLY || surface == Surface.DOCK_ONLY
                || surface == Surface.WIDGETS_ONLY) ? "" : ctx.settings.getString("desktop.videoWallpaper", "");
        if (!video.isBlank()) {
            java.nio.file.Path clip = com.dsx.core.BundleAssets.file(video);
            if (clip != null) {
                try {
                    wallpaperLayer.getChildren().clear();
                    wallpaperImage = null;
                    wallpaperView = null;
                    javafx.scene.media.MediaPlayer player = new javafx.scene.media.MediaPlayer(
                            new javafx.scene.media.Media(clip.toUri().toString()));
                    player.setMute(true);
                    player.setCycleCount(javafx.scene.media.MediaPlayer.INDEFINITE);
                    // A codec the platform does not have fails asynchronously, with no exception anywhere: the player
                    // just never produces a frame. This is the line that says so instead of leaving a black desktop.
                    player.setOnError(() -> com.dsx.core.Log.error("video wallpaper player error: "
                            + (player.getError() == null ? "unknown" : player.getError().getMessage())));
                    final String clipName = clip.getFileName().toString();
                    player.setOnReady(() -> com.dsx.core.Log.info("video wallpaper playing " + clipName + ", "
                            + (int) player.getMedia().getWidth() + "x" + (int) player.getMedia().getHeight()
                            + ", " + Math.round(player.getMedia().getDuration().toSeconds()) + " s"));
                    javafx.scene.media.MediaView view = new javafx.scene.media.MediaView(player);
                    view.setPreserveRatio(false);
                    view.fitWidthProperty().bind(wallpaperLayer.widthProperty());
                    view.fitHeightProperty().bind(wallpaperLayer.heightProperty());
                    wallpaperLayer.getChildren().add(view);
                    player.play();
                    videoPlayer = player;
                    return;
                } catch (Throwable t) {
                    com.dsx.core.Log.warn("video wallpaper failed, drawing the theme's still instead: " + com.dsx.core.Log.describe(t));
                }
            }
        }
        if (videoPlayer != null) { videoPlayer.stop(); videoPlayer = null; }
        // A wallpaper the user chose from their own device is the wallpaper: it replaces the theme's still on the real
        // desktop, not only inside the application. Anything unreadable falls through to the theme's own wallpaper.
        String chosen = (surface == Surface.OVERLAY_ONLY || surface == Surface.DOCK_ONLY
                || surface == Surface.WIDGETS_ONLY) ? "" : ctx.settings.getString("desktop.wallpaper.lastPath", "");
        if (chosen != null && !chosen.isBlank()) {
            try {
                java.nio.file.Path picked = java.nio.file.Path.of(chosen);
                if (java.nio.file.Files.isRegularFile(picked)) {
                    Image image = new Image(picked.toUri().toString(), 0, 0, true, true, false);
                    if (!image.isError() && image.getWidth() > 0) {
                        wallpaperLayer.getChildren().clear();
                        wallpaperImage = image;
                        wallpaperLuma = middleLuma(image);
                        ImageView view = new ImageView(image);
                        view.setPreserveRatio(false);
                        view.setSmooth(true);
                        view.fitWidthProperty().bind(widthProperty());
                        // The wallpaper ends where the dock's strip begins, so no artwork is cut in half by the bar.
            view.fitHeightProperty().bind(heightProperty().subtract(dock.heightProperty()));
                        view.setMouseTransparent(true);
                        wallpaperView = view;
                        wallpaperLayer.getChildren().add(view);
                        return;
                    }
                }
            } catch (Throwable t) {
                com.dsx.core.Log.warn("chosen wallpaper could not be used, drawing the theme's own: "
                        + com.dsx.core.Log.describe(t));
            }
        }
        wallpaperLayer.getChildren().clear();
        if (spec != null && spec.deep == DesktopThemeSpec.Deep.ANIMATED) {
            applyAnimatedWallpaper();
            return;
        }
        Path file = AppPaths.root().resolve("backgrounds").resolve(spec.key() + ".jpg");
        String resource = "/backgrounds/" + spec.key() + ".jpg";
        String uri = Files.isRegularFile(file) ? file.toUri().toString()
                : (DesktopExperience.class.getResource(resource) != null
                    ? DesktopExperience.class.getResource(resource).toExternalForm() : null);
        wallpaperLuma = -1;
        if (uri != null) {
            // Which background, and where it came from: the layer's own path had no line saying this, so a scene that
            // painted the theme and a desktop that did not could not be told apart from the log.
            com.dsx.core.Log.info("desktop layer: theme background " + spec.key() + " from "
                    + (Files.isRegularFile(file) ? file.toString() : "inside the package"));
            // synchronous load: the pixels have to be readable to measure the wallpaper's brightness
            Image image = new Image(uri, 0, 0, true, true, false);
            wallpaperImage = image;
            wallpaperLuma = middleLuma(image);
            ImageView view = new ImageView(image);
            view.setPreserveRatio(false);
            view.setSmooth(true);
            view.fitWidthProperty().bind(widthProperty());
            view.fitHeightProperty().bind(heightProperty().subtract(dock.heightProperty()));
            view.setMouseTransparent(true);
            wallpaperView = view;
            wallpaperLayer.getChildren().add(view);
            return;
        }
        wallpaperView = null;
        wallpaperImage = null;
        Region gradient = new Region();
        gradient.setBackground(new javafx.scene.layout.Background(new javafx.scene.layout.BackgroundFill(
                new LinearGradient(0, 0, 1, 1, true, CycleMethod.NO_CYCLE,
                        new Stop(0, Color.web(spec.background)),
                        new Stop(0.6, Color.web(spec.panel)),
                        new Stop(1, Color.web(spec.accent).deriveColor(0, 1, 0.45, 1))), null, null)));
        gradient.setMinHeight(200);
        Label missing = new Label(T.fmt("The wallpaper for theme {0} has not been generated yet, so this is the theme palette only.", spec.key()));
        missing.getStyleClass().add("metric-note");
        missing.setStyle("-fx-text-fill: " + spec.text + ";");
        StackPane.setAlignment(missing, Pos.BOTTOM_LEFT);
        wallpaperLayer.getChildren().addAll(gradient, missing);
    }

    /**
     * Slides the wallpaper so its subject moves away from the clock. A centred clock keeps the composition centred;
     * a clock pushed to one side would otherwise sit on top of the wallpaper's own focal point.
     */
    private void alignWallpaper() {
        if (wallpaperView == null || clock == null || getScene() == null) return;
        Image image = wallpaperView.getImage();
        if (image == null || image.getWidth() <= 0 || image.getHeight() <= 0) return;
        javafx.geometry.Bounds clockBounds = clock.localToScene(clock.getLayoutBounds());
        javafx.geometry.Bounds own = localToScene(getLayoutBounds());
        if (clockBounds == null || own == null || own.getWidth() <= 0) return;

        double imageW = image.getWidth();
        double imageH = image.getHeight();
        // The crop has to carry the pane's own aspect ratio. The view stretches the viewport to fill the pane
        // (preserveRatio is off so there is never a letterbox), so a crop of a different shape would be
        // stretched non-uniformly and every scene would look squashed or widened.
        double paneW = Math.max(1, own.getWidth());
        double paneH = Math.max(1, own.getHeight());
        double aspect = paneW / paneH;
        double maxW = imageW / WALLPAPER_CROP;
        double maxH = imageH / WALLPAPER_CROP;
        double viewW;
        double viewH;
        if (maxW / maxH > aspect) {
            viewH = maxH;
            viewW = viewH * aspect;
        } else {
            viewW = maxW;
            viewH = viewW / aspect;
        }
        double slackX = Math.max(0, (imageW - viewW) / 2);
        double slackY = Math.max(0, (imageH - viewH) / 2);

        double dx = (clockBounds.getMinX() + clockBounds.getWidth() / 2) - (own.getMinX() + own.getWidth() / 2);
        double dy = (clockBounds.getMinY() + clockBounds.getHeight() / 2) - (own.getMinY() + own.getHeight() / 2);
        // slide the visible window in the image, in window pixels, then map to source pixels
        double shiftWin = Math.max(-slackX, Math.min(slackX, -dx * 0.9));
        double shiftWinY = Math.max(-slackY, Math.min(slackY, -dy * 0.35));
        double srcX = slackX - shiftWin;
        double srcY = slackY - shiftWinY;
        wallpaperView.setViewport(new javafx.geometry.Rectangle2D(srcX, srcY, viewW, viewH));
        if (Boolean.getBoolean("dsx.debug.wall")) {
            System.out.println("WALLDBG dx=" + dx + " shiftWin=" + shiftWin + " srcX=" + srcX
                    + " view=" + viewW + "x" + viewH);
            // the visible slice of the image as fractions, so a check can map image coordinates into the pane
            System.out.println("VIEWPORT " + (srcX / imageW) + " " + (srcY / imageH) + " "
                    + (viewW / imageW) + " " + (viewH / imageH));
        }
    }

    @Override
    protected void layoutChildren() {
        super.layoutChildren();
        alignWallpaper();
    }

    /** Mean brightness of the middle of an image, where the clock and most cards sit. */
    private static double middleLuma(Image image) {
        javafx.scene.image.PixelReader pr = image.getPixelReader();
        if (pr == null) return -1;
        int w = (int) image.getWidth();
        int h = (int) image.getHeight();
        int step = Math.max(1, w / 72);
        double sum = 0;
        int n = 0;
        for (int y = (int) (h * 0.10); y < h * 0.90; y += step) {
            for (int x = (int) (w * 0.15); x < w * 0.85; x += step) {
                javafx.scene.paint.Color c = pr.getColor(x, y);
                sum += 0.2126 * c.getRed() + 0.7152 * c.getGreen() + 0.0722 * c.getBlue();
                n++;
            }
        }
        return n == 0 ? -1 : sum / n;
    }

    /** Rough perceived brightness of a #RRGGBB colour, 0 dark to 1 light. */
    private static double luminance(String hex) {
        String h = hex.startsWith("#") ? hex.substring(1) : hex;
        int r = Integer.parseInt(h.substring(0, 2), 16);
        int g = Integer.parseInt(h.substring(2, 4), 16);
        int b = Integer.parseInt(h.substring(4, 6), 16);
        return (0.2126 * r + 0.7152 * g + 0.0722 * b) / 255.0;
    }

    /** Blends two #RRGGBB colours, t of the way from a to b. */
    private static String mixHex(String a, String b, double t) {
        String ha = a.startsWith("#") ? a.substring(1) : a;
        String hb = b.startsWith("#") ? b.substring(1) : b;
        int[] out = new int[3];
        for (int i = 0; i < 3; i++) {
            int ca = Integer.parseInt(ha.substring(i * 2, i * 2 + 2), 16);
            int cb = Integer.parseInt(hb.substring(i * 2, i * 2 + 2), 16);
            out[i] = (int) Math.round(ca + (cb - ca) * t);
        }
        return String.format("#%02X%02X%02X", out[0], out[1], out[2]);
    }

    /** Multiplies a #RRGGBB colour by a factor, for ink derived from the theme's own background. */
    /** The darkest shade of a colour that clears a contrast ratio against a white card. */
    private static String fitShade(String hex, double target) {
        String shade = hex;
        for (double f = 1.0; f >= 0.05; f -= 0.05) {
            shade = shadeHex(hex, f);
            if (contrast(Color.web(shade), Color.WHITE) >= target) break;
        }
        return shade;
    }

    private static String hexOf(Color c) {
        return String.format(Locale.ROOT, "#%02X%02X%02X",
                (int) Math.round(c.getRed() * 255), (int) Math.round(c.getGreen() * 255),
                (int) Math.round(c.getBlue() * 255));
    }

    private static String shadeHex(String hex, double factor) {
        String h = hex.startsWith("#") ? hex.substring(1) : hex;
        int r = (int) Math.round(Math.min(255, Integer.parseInt(h.substring(0, 2), 16) * factor));
        int g = (int) Math.round(Math.min(255, Integer.parseInt(h.substring(2, 4), 16) * factor));
        int b = (int) Math.round(Math.min(255, Integer.parseInt(h.substring(4, 6), 16) * factor));
        return String.format("#%02X%02X%02X", r, g, b);
    }

    private static String rgba(String hex, double alpha) {
        Color c = Color.web(hex);
        return String.format(Locale.ROOT, "rgba(%d,%d,%d,%.2f)",
                (int) Math.round(c.getRed() * 255), (int) Math.round(c.getGreen() * 255),
                (int) Math.round(c.getBlue() * 255), alpha);
    }

    // ------------------------------------------------------------------ live loop

    private void startWorker() {
        worker = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "ryxo-desktop-live");
            t.setDaemon(true);
            return t;
        });
        worker.scheduleWithFixedDelay(() -> {
            try {
                // Under reduced effects the media and spectrum sample runs every fifteen seconds instead of every two.
                // The tick stays at two seconds so a change of setting takes effect without a restart; a skipped tick
                // costs one clock comparison.
                if (!sampleDue(reduced(), System.nanoTime() - lastSample)) return;
                lastSample = System.nanoTime();
                now = media.snapshot();
                double[] read = audio.read();
                Platform.runLater(() -> {
                    bands = read;
                    updateMedia();
                });
            } catch (Exception ignored) {
            }
        }, 0, 2, TimeUnit.SECONDS);
    }

    /** True when this tick should do the work: always, unless effects are reduced and the last sample was too recent. */
    static boolean sampleDue(boolean reduceEffects, long sinceLastSampleNanos) {
        return !reduceEffects || sinceLastSampleNanos >= REDUCED_SAMPLE_NANOS;
    }

    private boolean reduced() {
        return ctx != null && ctx.themeEngine != null && ctx.themeEngine.reduceEffects();
    }

    private void stopWorker() {
        if (worker != null) {
            worker.shutdownNow();
            worker = null;
        }
    }

    private void tick() {
        LocalTime nowTime = LocalTime.now();
        if (clock != null) clock.render(nowTime, LocalDate.now());
        Snapshot s = ctx.metrics.latest();
        if (s != null) latest = s;
        for (Runnable r : liveUpdaters) {
            try {
                r.run();
            } catch (Exception ignored) {
            }
        }
    }

    // ------------------------------------------------------------------ small helpers

    private List<String> tasks() {
        List<String> out = new ArrayList<>();
        for (String line : ctx.settings.getString("desktop.tasks", "").split("\n")) {
            if (!line.isBlank()) out.add(line);
        }
        return out;
    }

    private void saveTasks(List<String> tasks) {
        ctx.settings.set("desktop.tasks", String.join("\n", tasks));
        ctx.settings.save();
    }

    /** Local sidereal time from the real clock and the configured longitude; 0 when no place is set. */
    private double localSiderealHours() {
        String lon = ctx.settings.getString("weather.lon", "");
        if (lon.isBlank()) return 0;
        double longitude;
        try {
            longitude = Double.parseDouble(lon);
        } catch (NumberFormatException e) {
            return 0;
        }
        java.time.ZonedDateTime utc = java.time.ZonedDateTime.now(java.time.ZoneOffset.UTC);
        double jd = utc.toEpochSecond() / 86400.0 + 2440587.5;
        double t = (jd - 2451545.0) / 36525.0;
        double gmst = 280.46061837 + 360.98564736629 * (jd - 2451545.0) + 0.000387933 * t * t;
        double lst = (gmst + longitude) % 360.0;
        if (lst < 0) lst += 360;
        return lst / 15.0;
    }

    private static String gb(long bytes) {
        if (bytes >= 1024L * 1024 * 1024 * 1024) {
            return String.format(Locale.ROOT, "%.1f TB", bytes / (1024.0 * 1024.0 * 1024.0 * 1024.0));
        }
        return String.format(Locale.ROOT, "%.1f GB", bytes / (1024.0 * 1024.0 * 1024.0));
    }

    private static String rate(double bytesPerSecond) {
        if (bytesPerSecond < 0) return "0 B/s";
        if (bytesPerSecond < 1024) return Math.round(bytesPerSecond) + " B/s";
        if (bytesPerSecond < 1024 * 1024) return String.format(Locale.ROOT, "%.1f KB/s", bytesPerSecond / 1024.0);
        return String.format(Locale.ROOT, "%.1f MB/s", bytesPerSecond / (1024.0 * 1024.0));
    }

    // ------------------------------------------------------------------ deep themes

    /** True when an animated wallpaper should actually move here: reduced motion wins, then the user's choice. */
    private boolean deepAnimated() {
        if (ctx.themeEngine != null && ctx.themeEngine.reduceEffects()) return false;
        String choice = ctx.settings.getString("desktop.animatedWallpaper", "");
        if (!choice.isBlank()) return Boolean.parseBoolean(choice);
        // Animation is the feature, so every edition keeps it: Lite used to switch it off by default, which quietly
        // stripped the ten animated themes from the edition that ships the themes. Performance mode stays the only
        // switch that stops it.
        return true;
    }

    /**
     * A deep theme whose background is drawn live. The wallpaper layer gets a canvas instead of an image, the canvas
     * is a function of elapsed time, and the cost of drawing it is measured and shown rather than described.
     */
    private void applyAnimatedWallpaper() {
        wallpaperImage = null;
        wallpaperView = null;
        wallpaperLuma = -1;
        DeepWalls.Style style;
        try {
            style = DeepWalls.Style.valueOf(spec.deepStyle.toUpperCase(java.util.Locale.ROOT));
        } catch (Exception e) {
            style = DeepWalls.Style.AURORA;
        }
        boolean animate = deepAnimated();
        animatedWalls = new DeepWalls(spec, style, animate);
        animatedWalls.widthProperty().bind(widthProperty());
        animatedWalls.heightProperty().bind(heightProperty().subtract(dock.heightProperty()));
        wallpaperLayer.getChildren().add(animatedWalls);

        javafx.scene.control.Button chip = new javafx.scene.control.Button();
        chip.getStyleClass().add("ghost-button");
        chip.setStyle("-fx-text-fill: " + spec.text + ";");
        StackPane.setAlignment(chip, Pos.BOTTOM_RIGHT);
        StackPane.setMargin(chip, new Insets(0, 18, 18, 0));
        chip.setOnAction(e -> {
            boolean on = animatedWalls != null && !animatedWalls.animated();
            ctx.settings.set("desktop.animatedWallpaper", on ? "true" : "false");
            setTheme(spec);
        });
        chip.setText(chipText(animate));
        wallpaperLayer.getChildren().add(chip);

        Platform.runLater(() -> {
            animatedWalls.start();
            javafx.animation.PauseTransition wait = new javafx.animation.PauseTransition(Duration.seconds(2.5));
            wait.setOnFinished(e -> chip.setText(chipText(animate)));
            wait.play();
        });
    }

    /** The state of the wallpaper and what it costs, in words, so neither is an adjective. */
    private String chipText(boolean animate) {
        String state = animate ? "Animated wallpaper: on" : "Animated wallpaper: frozen";
        String cost = animatedWalls == null ? "" : animatedWalls.costText();
        String hint = animate ? "Turn off" : "Turn on";
        return state + "  -  " + cost + "  -  " + hint;
    }

    /** The real dock, clock and media tile, for capture only: the site shows what ships, not a drawing of it. */
    public javafx.scene.Node dockNode() { return dock; }

    public javafx.scene.Node clockNode() { return clock; }

    public javafx.scene.Node mediaNode() { return mediaTile; }
}
