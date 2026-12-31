package com.dsx.widgets;

import com.dsx.core.Log;
import com.dsx.i18n.T;
import com.dsx.metrics.Snapshot;
import com.dsx.ui.AppContext;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Rectangle2D;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.TextArea;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.stage.Stage;
import javafx.stage.Screen;
import javafx.stage.StageStyle;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

/**
 * Desktop widgets: small always-on-top frameless windows that sit over the desktop.
 * They read the same live metrics as the dashboard; none of them invent values.
 */
public final class WidgetHost {
    private final AppContext ctx;
    private final Map<String, Stage> stages = new LinkedHashMap<>();
    private final Map<String, Label> valueLabels = new HashMap<>();
    private final Map<String, TextArea> notes = new HashMap<>();
    private final List<Widget> widgets = new ArrayList<>();
    private final List<Runnable> listeners = new ArrayList<>();
    private final Map<String, Label> mediaTitles = new HashMap<>();
    private final Map<String, Label> mediaProgress = new HashMap<>();
    private final Map<String, ProgressBar> mediaBars = new HashMap<>();
    private final Map<String, Button> mediaPlay = new HashMap<>();
    private final Map<String, List<Button>> mediaButtons = new HashMap<>();
    private java.util.concurrent.ScheduledExecutorService mediaWorker;

    public WidgetHost(AppContext ctx) {
        this.ctx = ctx;
        // load() is called once by the application when the desktop is restored; calling it here as well put every
        // saved widget on the desktop twice, and each save then wrote both copies back.
        ctx.metrics.addListener(s -> Platform.runLater(() -> render(s)));
        javafx.animation.Timeline clock = new javafx.animation.Timeline(
                new javafx.animation.KeyFrame(javafx.util.Duration.seconds(1), e -> renderClock()));
        clock.setCycleCount(javafx.animation.Timeline.INDEFINITE);
        clock.play();
    }

    /** Called after the widget list changes, so a page that lists the widgets follows it instead of going stale. */
    public void addListener(Runnable listener) {
        if (listener != null) listeners.add(listener);
    }

    private void fireChanged() {
        for (Runnable r : new ArrayList<>(listeners)) {
            try {
                r.run();
            } catch (RuntimeException e) {
                Log.warn("a widget change listener failed: " + Log.describe(e));
            }
        }
    }

    public List<Widget> widgets() { return widgets; }

    /**
     * The window title of a widget: the kind and the widget's own id, so two clocks are two windows to the platform
     * and not one. Pass-through is applied to a window by its title, and a title shared by every widget of a kind meant
     * the platform could be handed the wrong window - or, if another program had a window of that name, that program.
     */
    public static String windowTitle(Widget w) {
        String kind = T.t(w.kind == null ? "Widget" : w.kind.label);
        String id = w.id == null || w.id.isBlank() ? "" : " " + w.id;
        return "Ryxo " + kind + id;
    }

    /** Pins or unpins a widget and its window with it. Answers in words, like every other widget action. */
    public String setPinned(Widget w, boolean pinned) {
        String said = WidgetMenu.setPinned(w, pinned);
        Stage s = stages.get(w.id);
        if (s != null) s.setAlwaysOnTop(w.pinned);
        save();
        return said;
    }

    /**
     * Turns click pass-through on or off. The state is only recorded when the platform actually did it, so a widget
     * that still takes the mouse never claims otherwise.
     */
    public String setPassThrough(Widget w, boolean through) {
        Stage s = stages.get(w.id);
        String title = s == null ? windowTitle(w) : s.getTitle();
        boolean applied = com.dsx.desktop.ClickThrough.apply(title, through);
        String said = WidgetMenu.setPassThrough(w, through, applied, com.dsx.desktop.ClickThrough.why());
        save();
        return said;
    }

    /** Whether this machine can make a widget window ignore the mouse. */
    public boolean canPassThrough() { return com.dsx.desktop.ClickThrough.supported(); }

    /** Why it cannot, for the places that have to say so. */
    public String passThroughWhy() { return com.dsx.desktop.ClickThrough.why(); }

    /**
     * Reads the widgets saved in settings. Called at startup, so the desktop comes back as he left it.
     * It replaces what is in memory rather than adding to it, and a repeated id is only taken once, so a settings file
     * that already carries duplicates heals instead of growing.
     */
    public void load() {
        widgets.clear();
        Set<String> seen = new LinkedHashSet<>();
        for (Object o : ctx.settings.getList("desktop.widgets")) {
            if (o instanceof Map) {
                @SuppressWarnings("unchecked") Map<String, Object> m = (Map<String, Object>) o;
                Widget w = Widget.fromMap(m);
                if (seen.add(w.id)) widgets.add(w);
            }
        }
        // The older build pinned every widget, so a settings file written by it carries "pinned": true on cards the
        // person never pinned and could not unpin without finding the menu. Once, after that build, every saved card
        // is unpinned; from then on the flag is the person's own, and the menu pins one again in one press.
        if (!ctx.settings.getBool("desktop.widgets.unpinnedOnce", false)) {
            boolean changed = false;
            for (Widget w : widgets) {
                if (w.pinned) {
                    w.pinned = false;
                    changed = true;
                }
            }
            ctx.settings.set("desktop.widgets.unpinnedOnce", true);
            ctx.settings.save();
            if (changed) {
                Log.info("widgets: " + widgets.size() + " saved card(s) came from a build that pinned them; all are"
                        + " unpinned now, and the menu still pins one on request");
                save();
            }
        }
    }

    public void save() {
        List<Object> list = new ArrayList<>();
        for (Widget w : widgets) list.add(w.toMap());
        ctx.settings.set("desktop.widgets", list);
        ctx.settings.save();
        fireChanged();
    }

    public Widget add(WidgetKind kind) {
        Widget w = new Widget();
        w.kind = kind;
        w.id = kind.name().toLowerCase() + "-" + (System.currentTimeMillis() % 100000);
        w.x = 140 + (widgets.size() % 5) * 40;
        w.y = 140 + (widgets.size() % 5) * 40;
        switch (kind) {
            case CLOCK: w.w = 240; w.h = 110; break;
            case CALENDAR: w.w = 260; w.h = 240; break;
            case NOTES: w.w = 260; w.h = 200; break;
            default: w.w = 230; w.h = 120;
        }
        widgets.add(w);
        save();
        open(w);
        fireChanged();
        return w;
    }

    /** Whether a widget's window is open right now. */
    public boolean isOpen(String id) { return id != null && stages.containsKey(id); }

    /**
     * Makes the records and the open windows match this list, for a layout that came back.
     *
     * <p>A widget the list no longer has closes its window and loses its record; a widget the list has back gets its
     * record and its window. Removal and restore therefore go through the same two paths the desktop already uses -
     * close and forget, or add and open - and the store is saved once at the end, so nothing is held that was never
     * written.
     */
    public void restoreRecords(List<Widget> wanted) {
        java.util.Set<String> keep = new java.util.LinkedHashSet<>();
        for (Widget w : wanted) if (w != null && w.id != null) keep.add(w.id);
        for (Widget w : new ArrayList<>(widgets)) {
            if (keep.contains(w.id)) continue;
            Stage s = stages.remove(w.id);
            if (s != null) s.close();
            forget(w.id);
            widgets.remove(w);
        }
        for (Widget w : wanted) {
            if (w == null || w.id == null || w.id.isBlank()) continue;
            boolean have = false;
            for (Widget x : widgets) if (x.id.equals(w.id)) { have = true; break; }
            if (have) continue;
            widgets.add(w);
            if (w.visible) open(w);
        }
        save();
        // Add and remove both tell the listeners; a restore that did not would leave the Widget Studio page in another
        // tab showing a panel that is gone, or missing one that is back, until something else happened to change.
        fireChanged();
    }

    public void remove(Widget w) {
        Stage s = stages.remove(w.id);
        if (s != null) s.close();
        forget(w.id);
        widgets.remove(w);
        save();
        fireChanged();
    }

    /** Drops the live labels and buttons of a widget whose window is gone. */
    private void forget(String id) {
        mediaTitles.remove(id);
        mediaProgress.remove(id);
        mediaBars.remove(id);
        mediaPlay.remove(id);
        mediaButtons.remove(id);
    }

    /** One worker for every open music widget: one read of the player every two seconds, not one per widget. */
    private void ensureMediaWorker() {
        if (mediaWorker != null) return;
        mediaWorker = java.util.concurrent.Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "ryxo-widget-media");
            t.setDaemon(true);
            return t;
        });
        mediaWorker.scheduleWithFixedDelay(() -> {
            if (mediaTitles.isEmpty()) return;
            com.dsx.desktop.MediaSession.Now n = ctx.media.snapshot();
            Platform.runLater(() -> applyMedia(n));
        }, 0, 2, java.util.concurrent.TimeUnit.SECONDS);
    }

    /** Sends the player a command and re-reads it, so the widget shows what the player did and not what was clicked. */
    private void mediaCommand(String id, java.util.function.BooleanSupplier command) {
        java.util.concurrent.CompletableFuture.runAsync(() -> {
            boolean accepted = command.getAsBoolean();
            com.dsx.desktop.MediaSession.Now n = ctx.media.snapshot();
            Platform.runLater(() -> {
                applyMedia(n);
                Label l = mediaProgress.get(id);
                if (l != null && !accepted) l.setText(com.dsx.i18n.T.t("The player did not accept that command."));
            });
        });
    }

    private void applyMedia(com.dsx.desktop.MediaSession.Now n) {
        for (Map.Entry<String, Label> e : mediaTitles.entrySet()) {
            e.getValue().setText(n.available ? n.describe() : n.reason);
            Label at = mediaProgress.get(e.getKey());
            if (at != null) at.setText(n.progress());
            ProgressBar bar = mediaBars.get(e.getKey());
            if (bar != null) {
                double through = n.fraction();
                bar.setVisible(through >= 0);
                bar.setManaged(through >= 0);
                if (through >= 0) bar.setProgress(through);
            }
            Button play = mediaPlay.get(e.getKey());
            if (play != null) play.setText(n.playGlyph());
            List<Button> buttons = mediaButtons.get(e.getKey());
            if (buttons != null) for (Button b : buttons) b.setDisable(!n.available);
        }
    }

    /**
     * Replaces every widget with the given set, closing the windows that are open.
     * Used when a saved profile puts a different desktop back.
     */
    public void replaceAll(List<Widget> next) {
        for (Stage s : new ArrayList<>(stages.values())) s.close();
        stages.clear();
        widgets.clear();
        for (Widget w : next) {
            if (w.id == null || w.id.isBlank()) w.id = w.kind.name().toLowerCase() + "-" + (System.currentTimeMillis() % 100000);
            widgets.add(w);
        }
        save();
        openAll();
        fireChanged();
    }

    /**
     * Puts every open widget window where its record now says it goes. Called after the layout studio moves a
     * widget, so the change is on screen at once rather than after a restart.
     */
    public void reseat() {
        for (Widget w : widgets) place(w);
        save();
    }

    public void toggle(Widget w) {
        w.visible = !w.visible;
        save();
        reconcile();
    }

    /**
     * What should happen to the open windows once the records have changed: which stages to close, which to open and
     * which to move. Pure and free of JavaFX, so the rule is checked headlessly by WidgetReconcileTest, and the host
     * only carries it out.
     *
     * <p>This is the step the desktop was missing. Every record change used to end in {@code openAll()}, which opens
     * the visible widgets and never closes or moves anything, so a widget that was hidden or removed kept its window,
     * and a widget that was resized or tidied kept its old geometry until the next start. Two of those - the
     * right-click Close and the studio's Showing checkbox - also took a path of their own, one that closed every
     * window on the desktop.
     */
    public static final class Plan {
        /** Stages to close: the record is gone, or it says the widget is not showing. */
        public final List<String> close = new ArrayList<>();
        /** Visible records with no stage: widgets that should be on the desktop and are not. */
        public final List<String> open = new ArrayList<>();
        /** Open stages whose record may have moved or resized: windows to put where the record says. */
        public final List<String> place = new ArrayList<>();
    }

    public static Plan plan(List<Widget> records, java.util.Collection<String> openIds) {
        Plan p = new Plan();
        Map<String, Widget> byId = new LinkedHashMap<>();
        for (Widget w : records) if (w.id != null) byId.put(w.id, w);
        for (String id : openIds) {
            Widget w = byId.get(id);
            if (w == null || !w.visible) p.close.add(id);
            else p.place.add(id);
        }
        for (Widget w : records) {
            if (w.visible && w.id != null && w.kind != null && w.kind.functional && !openIds.contains(w.id)) {
                p.open.add(w.id);
            }
        }
        return p;
    }

    /** Makes the open windows match the records: closes what is hidden or gone, opens what is missing, moves the rest. */
    public void reconcile() {
        Plan p = plan(widgets, stages.keySet());
        for (String id : p.close) {
            Stage s = stages.remove(id);
            if (s != null) s.close();
            forget(id);
        }
        for (Widget w : widgets) if (p.open.contains(w.id)) open(w);
        for (Widget w : widgets) if (p.place.contains(w.id)) place(w);
    }

    /**
     * The record made usable before a window is built or moved from it. One call at the top of {@link #open} and one
     * in {@link #place}, so the two paths that turn a stored number into a window size cannot disagree, and so the
     * rule can be driven by a test without a display.
     */
    public static Widget prepare(Widget w) {
        if (w == null) return null;
        w.w = LayoutImport.size(w.w, 200);
        w.h = LayoutImport.size(w.h, 120);
        // A window cannot be larger than the screen it opens on. 4000x4000 on a 1440x900 screen is a window whose edges
        // a person cannot reach: the size is clamped to the bounds of the screen the widget lands on, here, where
        // prepare already sits. The position stays clampToScreens' job.
        java.awt.Rectangle screen = screenFor(w.x, w.y);
        if (screen != null) {
            w.w = Math.min(w.w, screen.width);
            w.h = Math.min(w.h, screen.height);
        }
        return w;
    }

    /**
     * The bounds of the screen a widget at this position belongs to, in the same units the sizes use. Null when there
     * is no screen to ask - a headless run - in which case the size is left as the layout clamp left it rather than
     * guessed at.
     */
    static java.awt.Rectangle screenFor(double x, double y) {
        try {
            List<Rectangle2D> screens = screenBounds();
            if (screens.isEmpty()) return null;
            Rectangle2D pick = screens.get(0);
            for (Rectangle2D r : screens) {
                if (x >= r.getMinX() && x <= r.getMaxX() && y >= r.getMinY() && y <= r.getMaxY()) { pick = r; break; }
            }
            return new java.awt.Rectangle((int) Math.floor(pick.getWidth()), (int) Math.floor(pick.getHeight()));
        } catch (Throwable noToolkit) {
            return null;
        }
    }

    /** Puts one open window where its record says, without touching the records or saving them. */
    private void place(Widget w) {
        Stage s = stages.get(w.id);
        if (s == null) return;
        // A record written by an older build or edited by hand reaches the stage through here, so the size is
        // clamped at the last point before it becomes a window rather than only where it was read.
        prepare(w);
        double[] fixed = clampToScreens(w.x, w.y, w.w, w.h, screenBounds());
        w.x = fixed[0];
        w.y = fixed[1];
        s.setX(w.x);
        s.setY(w.y);
        s.setWidth(w.w);
        s.setHeight(w.h);
    }

    /**
     * Writes a set of rectangles onto the widgets they belong to, clamped to the screens, and reports how many
     * changed. The layout studio and its test both go through here, so what the test proves is what the page does.
     */
    public static int applyRects(List<Widget> live, java.util.Map<String, double[]> rects, List<Rectangle2D> screens) {
        int moved = 0;
        for (Widget w : live) {
            double[] r = rects.get(w.id);
            if (r == null) continue;
            // The size goes through the same rule the importer uses: this used to clamp the position and assign w and
            // h straight from the rectangle, so a number a hand-edited layout could carry sized a real window.
            double width = LayoutImport.size(r[2], w.w);
            double height = LayoutImport.size(r[3], w.h);
            double[] fixed = clampToScreens(r[0], r[1], width, height, screens);
            if (w.x != fixed[0] || w.y != fixed[1] || w.w != width || w.h != height) moved++;
            w.x = fixed[0];
            w.y = fixed[1];
            w.w = width;
            w.h = height;
        }
        return moved;
    }

    /** How much of a widget has to stay on a screen for the mouse to reach it. */
    static final double GRAB_W = 80, GRAB_H = 40;

    /**
     * Pulls a widget back onto a visible screen. A widget keeps its place while a grabbable part of it sits on some
     * screen, so a deliberate half-off position survives. One that would be lost, because a monitor was unplugged, the
     * resolution changed or a saved position is off every display, moves onto the nearest screen, inset from its edge.
     */
    public static double[] clampToScreens(double x, double y, double w, double h, List<Rectangle2D> screens) {
        if (screens == null || screens.isEmpty()) return new double[]{x, y};
        double bestDistance = Double.MAX_VALUE;
        Rectangle2D nearest = screens.get(0);
        for (Rectangle2D s : screens) {
            double overlapW = Math.min(x + w, s.getMaxX()) - Math.max(x, s.getMinX());
            double overlapH = Math.min(y + h, s.getMaxY()) - Math.max(y, s.getMinY());
            if (overlapW >= GRAB_W && overlapH >= GRAB_H) return new double[]{x, y};
            double nearX = Math.max(s.getMinX(), Math.min(x, s.getMaxX()));
            double nearY = Math.max(s.getMinY(), Math.min(y, s.getMaxY()));
            double distance = Math.hypot(nearX - x, nearY - y);
            if (distance < bestDistance) {
                bestDistance = distance;
                nearest = s;
            }
        }
        double width = Math.min(w, nearest.getWidth());
        double height = Math.min(h, nearest.getHeight());
        double fixedX = Math.max(nearest.getMinX() + 24, Math.min(x, nearest.getMaxX() - width - 24));
        double fixedY = Math.max(nearest.getMinY() + 24, Math.min(y, nearest.getMaxY() - height - 24));
        return new double[]{fixedX, fixedY};
    }

    /** Every screen's usable area, in one place so the widgets and their test ask the same question. */
    public static List<Rectangle2D> screenBounds() {
        List<Rectangle2D> out = new ArrayList<>();
        for (Screen s : Screen.getScreens()) out.add(s.getVisualBounds());
        return out;
    }

    /** Re-clamps every open widget after a display is added, removed or resized, so none is left off the desktop. */
    public void reflowToScreens() {
        for (Widget w : widgets) {
            Stage s = stages.get(w.id);
            if (s == null) continue;
            double[] fixed = clampToScreens(w.x, w.y, w.w, w.h, screenBounds());
            if (fixed[0] != w.x || fixed[1] != w.y) {
                Log.info("widget " + w.kind.label + " brought back on screen from " + (int) w.x + "," + (int) w.y);
                w.x = fixed[0];
                w.y = fixed[1];
                s.setX(w.x);
                s.setY(w.y);
            }
        }
        save();
    }

    private boolean screensWatched;

    public void openAll() {
        if (!screensWatched) {
            screensWatched = true;
            // A display added, removed or resized re-clamps every widget, so none is left off the desktop.
            Screen.getScreens().addListener((javafx.collections.ListChangeListener<Screen>) change -> reflowToScreens());
        }
        for (Widget w : widgets) if (w.visible) open(w);
        reconcile();
        fireChanged();
    }

    private void open(Widget w) {
        if (stages.containsKey(w.id)) return;
        // Before anything reads the record's geometry: the Scene below is built from w.w and w.h, and the record may
        // have been written by an older build or edited by hand. open() is the path every widget takes on a fresh
        // start - reconcile() only calls place() for stages that are already open - so a clamp that lived only in
        // place() never ran for the window that was created at 1e9 or NaN.
        prepare(w);
        if (!w.kind.functional) {
            ctx.notifications.warn(w.kind.label + " unavailable",
                    w.kind.description);
            return;
        }
        Stage s = new Stage(StageStyle.TRANSPARENT);
        s.initOwner(null);
        s.setAlwaysOnTop(w.pinned);
        s.setTitle(windowTitle(w));

        VBox box = new VBox(4);
        box.setPadding(new Insets(12, 14, 12, 14));
        box.setStyle("-fx-background-color: rgba(12,14,20,0.82); -fx-background-radius: 14; -fx-border-radius: 14; -fx-border-color: rgba(255,255,255,0.12);");
        Label title = new Label(T.t(w.kind.label).toUpperCase());
        title.setStyle("-fx-text-fill: rgba(255,255,255,0.55); -fx-font-size: 9.5px; -fx-font-weight: bold;");
        Label value = new Label("");
        value.setStyle("-fx-text-fill: #ffffff; -fx-font-size: 22px; -fx-font-weight: bold;");
        value.setWrapText(true);
        box.getChildren().addAll(title, value);
        valueLabels.put(w.id, value);

        if (w.kind == WidgetKind.NOTES) {
            TextArea area = new TextArea(w.text);
            area.setPrefRowCount(6);
            area.setStyle("-fx-control-inner-background: rgba(255,255,255,0.06); -fx-text-fill: #ffffff; -fx-background-color: transparent;");
            area.textProperty().addListener((o, a, b) -> { w.text = b; save(); });
            box.getChildren().add(area);
            notes.put(w.id, area);
        }
        if (w.kind == WidgetKind.CALENDAR) {
            Label month = new Label(monthText());
            month.setStyle("-fx-text-fill: rgba(255,255,255,0.85); -fx-font-size: 12px;");
            month.setWrapText(true);
            box.getChildren().add(month);
        }
        if (w.kind == WidgetKind.MUSIC) {
            // The value label becomes the track line; the card carries the player's own position and length under it.
            value.setStyle("-fx-text-fill: #ffffff; -fx-font-size: 15px; -fx-font-weight: bold;");
            Label at = new Label("");
            at.setStyle("-fx-text-fill: rgba(255,255,255,0.74); -fx-font-size: 11px;");
            ProgressBar bar = new ProgressBar(0);
            bar.setMaxWidth(Double.MAX_VALUE);
            bar.setVisible(false);
            bar.setManaged(false);
            Button prev = new Button("\u23EE");
            Button play = new Button("\u25B6");
            Button next = new Button("\u23ED");
            for (Button b : new Button[]{prev, play, next}) {
                b.setStyle("-fx-background-color: rgba(255,255,255,0.10); -fx-text-fill: #ffffff;"
                        + " -fx-background-radius: 9; -fx-border-radius: 9; -fx-border-color: rgba(255,255,255,0.20);"
                        + " -fx-font-size: 12px; -fx-padding: 3 9 3 9;");
                b.setMinWidth(34);
                // No player on this machine means these would change nothing, so they start out unclickable.
                b.setDisable(true);
            }
            mediaTitles.put(w.id, value);
            mediaProgress.put(w.id, at);
            mediaBars.put(w.id, bar);
            mediaPlay.put(w.id, play);
            mediaButtons.put(w.id, List.of(prev, play, next));
            prev.setOnAction(e -> mediaCommand(w.id, ctx.media::previous));
            play.setOnAction(e -> mediaCommand(w.id, ctx.media::playPause));
            next.setOnAction(e -> mediaCommand(w.id, ctx.media::next));
            HBox row = new HBox(6, prev, play, next);
            row.setAlignment(Pos.CENTER_LEFT);
            box.getChildren().addAll(at, bar, row);
            ensureMediaWorker();
            applyMedia(ctx.media.snapshot());
        }

        // Right-click: close, pin, pass clicks through. The menu is attached to the widget's own surface, so a
        // pass-through widget is the only case where it cannot be reached from the widget - the studio covers that.
        javafx.scene.control.ContextMenu menu = new javafx.scene.control.ContextMenu();
        javafx.scene.control.MenuItem close = new javafx.scene.control.MenuItem(com.dsx.i18n.T.t("Close"));
        close.setOnAction(e -> { WidgetMenu.close(w); save(); reconcile(); });
        javafx.scene.control.CheckMenuItem pin = new javafx.scene.control.CheckMenuItem("Pin on top");
        pin.setSelected(w.pinned);
        pin.setOnAction(e -> { WidgetMenu.setPinned(w, pin.isSelected()); s.setAlwaysOnTop(w.pinned); save(); });
        javafx.scene.control.CheckMenuItem through = new javafx.scene.control.CheckMenuItem("Pass clicks through");
        through.setSelected(w.passThrough);
        if (!com.dsx.desktop.ClickThrough.supported()) {
            through.setDisable(true);
            javafx.scene.control.Tooltip.install(through.getStyleableNode() == null ? box : box,
                    new javafx.scene.control.Tooltip(com.dsx.desktop.ClickThrough.why()));
        }
        through.setOnAction(e -> {
            boolean applied = com.dsx.desktop.ClickThrough.apply(s.getTitle(), through.isSelected());
            String said = WidgetMenu.setPassThrough(w, through.isSelected(), applied,
                    com.dsx.desktop.ClickThrough.why());
            through.setSelected(w.passThrough);
            save();
            ctx.notifications.info(w.kind.label, said);
        });
        menu.getItems().addAll(close, pin, through);
        // The owner is the stage, not the node: a widget is an undecorated transparent window, and a popup owned by a
        // node inside it did not map on X11.
        box.setOnContextMenuRequested(e -> menu.show(s, e.getScreenX(), e.getScreenY()));

        // Screen coordinates on both ends of the drag. A scene coordinate is measured inside a node, and an Arabic
        // interface lays that node out right to left, so mixing a scene reading with a screen reading mirrored the
        // horizontal movement: the card went left when the hand went right.
        final double[] drag = new double[4];
        box.setOnMousePressed(e -> {
            drag[0] = e.getScreenX();
            drag[1] = e.getScreenY();
            drag[2] = s.getX();
            drag[3] = s.getY();
        });
        box.setOnMouseDragged(e -> {
            s.setX(drag[2] + (e.getScreenX() - drag[0]));
            s.setY(drag[3] + (e.getScreenY() - drag[1]));
            w.x = s.getX();
            w.y = s.getY();
        });
        box.setOnMouseReleased(e -> {
            double[] fixed = clampToScreens(w.x, w.y, w.w, w.h, screenBounds());
            if (fixed[0] != w.x || fixed[1] != w.y) {
                w.x = fixed[0];
                w.y = fixed[1];
                s.setX(w.x);
                s.setY(w.y);
            }
            save();
        });

        Scene scene = new Scene(box, w.w, w.h, Color.TRANSPARENT);
        s.setScene(scene);
        double[] onScreen = clampToScreens(w.x, w.y, w.w, w.h, screenBounds());
        w.x = onScreen[0];
        w.y = onScreen[1];
        s.setX(w.x);
        s.setY(w.y);
        s.setWidth(w.w);
        s.setHeight(w.h);
        s.show();
        // A widget is a surface on the desktop, not an application of its own. Until this call it had a taskbar button
        // and an Alt-Tab entry, so every skin looked like a second copy of the app in the taskbar - the publisher's
        // report. The call comes after the show because the window has no handle before it, and its answer is logged so
        // a build where the style did not take says so instead of looking the same as one where it did.
        boolean offTaskbar = com.dsx.desktop.WindowPresence.hideFromTaskbar(s.getTitle());
        Log.info("widget " + w.kind.label + " on the desktop: taskbar presence "
                + (offTaskbar ? "none" : "still a normal window (" + com.dsx.desktop.WindowPresence.why() + ")"));
        stages.put(w.id, s);
        // The size is on the line as well: a log that names where a window opened but not how big it is cannot show
        // that the record it was built from was usable, which is the thing this path had wrong.
        Log.info("widget opened: " + w.kind.label + " at " + (int) w.x + "," + (int) w.y
                + " size " + (int) w.w + "x" + (int) w.h);
        render(ctx.metrics.latest());
        renderClock();
    }

    private void renderClock() {
        String time = LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm:ss"));
        String date = LocalDate.now().format(DateTimeFormatter.ofPattern("EEE, dd MMM yyyy"));
        for (Widget w : widgets) {
            Label l = valueLabels.get(w.id);
            if (l == null) continue;
            if (w.kind == WidgetKind.CLOCK) l.setText(time + "\n" + date);
        }
    }

    private void render(Snapshot s) {
        if (s == null) return;
        for (Widget w : widgets) {
            Label l = valueLabels.get(w.id);
            if (l == null) continue;
            switch (w.kind) {
                case CPU:
                    l.setText(String.format(Locale.ROOT, "%.1f%%", s.cpuLoad) + "\n" + T.count(s.cores, "{0} thread", "{0} threads"));
                    break;
                case MEMORY:
                    l.setText(String.format(Locale.ROOT, "%.1f%%", s.ramUsedPct()) + "\n"
                            + T.fmt("{0} GB free", String.format(Locale.ROOT, "%.1f", s.ramAvailable / (1024.0 * 1024 * 1024))));
                    break;
                case NETWORK:
                    l.setText(T.fmt("{0} down", rate(s.netRxPerSec)) + "\n" + T.fmt("{0} up", rate(s.netTxPerSec)));
                    break;
                case STORAGE:
                    l.setText(String.format(Locale.ROOT, "%.1f%%", s.diskUsedPct()) + "\n"
                            + T.fmt("{0} GB free", String.format(Locale.ROOT, "%.1f", s.diskUsable / (1024.0 * 1024 * 1024))));
                    break;
                default:
                    break;
            }
        }
    }

    private static String rate(double bps) {
        if (bps < 1024) return String.format(Locale.ROOT, "%.0f B/s", bps);
        if (bps < 1024 * 1024) return String.format(Locale.ROOT, "%.0f KB/s", bps / 1024);
        return String.format(Locale.ROOT, "%.1f MB/s", bps / (1024 * 1024));
    }

    private static String monthText() {
        LocalDate today = LocalDate.now();
        LocalDate first = today.withDayOfMonth(1);
        StringBuilder b = new StringBuilder();
        b.append(today.getMonth().name().charAt(0)).append(today.getMonth().name().substring(1).toLowerCase()).append(' ').append(today.getYear()).append('\n');
        b.append("Mo Tu We Th Fr Sa Su\n");
        int shift = (first.getDayOfWeek().getValue() + 6) % 7;
        for (int i = 0; i < shift; i++) b.append("   ");
        for (int d = 1; d <= today.lengthOfMonth(); d++) {
            String cell = (d == today.getDayOfMonth()) ? "[" + d + "]" : String.valueOf(d);
            b.append(String.format("%3s", cell));
            if ((shift + d) % 7 == 0) b.append('\n');
        }
        return b.toString();
    }

    public void closeAll() {
        for (Stage s : stages.values()) s.close();
        stages.clear();
        mediaTitles.clear();
        mediaProgress.clear();
        mediaBars.clear();
        mediaPlay.clear();
        mediaButtons.clear();
    }
}
