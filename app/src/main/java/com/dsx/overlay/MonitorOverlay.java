package com.dsx.overlay;

import com.dsx.core.Log;
import com.dsx.core.Settings;
import com.dsx.hwmon.OverlayFields;
import com.dsx.i18n.T;
import com.dsx.sensors.Reading;
import com.dsx.sensors.SensorHub;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.stage.Stage;
import javafx.stage.StageStyle;
import javafx.util.Duration;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * The on-screen strip: the same numbers as the Gaming Center, read from the same sensor hub.
 *
 * <p>What it shows, how big it is and how opaque it is are settings, not constants. Locked by default, which makes
 * it click-through so every click reaches the game; unlocked, the user drags it and the position is remembered. It
 * draws over windowed and borderless games. An exclusive-fullscreen game owns the display and no ordinary window
 * can appear over it, which the Gaming Center says plainly instead of promising otherwise.
 */
public final class MonitorOverlay {

    /** The fields the user can tick, from {@link OverlayFields}. */
    public static final List<OverlayFields.Field> FIELDS = OverlayFields.ALL;

    public static final String DEFAULT_ROWS = "fps,cpu.load,gpu.load";

    private final Settings settings;
    private Stage stage;
    private Timeline tick;
    private VBox box;
    private final List<OverlayFields.Field> shown = new ArrayList<>();
    private final List<Label> labels = new ArrayList<>();
    private final java.util.concurrent.ExecutorService worker = java.util.concurrent.Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "ryxo-overlay-sensors");
        t.setDaemon(true);
        return t;
    });
    private final java.util.concurrent.atomic.AtomicBoolean reading = new java.util.concurrent.atomic.AtomicBoolean(false);
    private final java.util.concurrent.atomic.AtomicLong readNanosTotal = new java.util.concurrent.atomic.AtomicLong();
    private final java.util.concurrent.atomic.AtomicLong drawNanosTotal = new java.util.concurrent.atomic.AtomicLong();
    private final java.util.concurrent.atomic.AtomicLong refreshes = new java.util.concurrent.atomic.AtomicLong();
    /** The worst single read and draw, so the page can state a worst case and not only an average. */
    private final java.util.concurrent.atomic.AtomicLong readNanosMax = new java.util.concurrent.atomic.AtomicLong();
    private final java.util.concurrent.atomic.AtomicLong drawNanosMax = new java.util.concurrent.atomic.AtomicLong();
    private String lastText = "";

    public MonitorOverlay(Settings settings) {
        this.settings = settings;
    }

    public boolean visible() { return stage != null && stage.isShowing(); }

    /** The fields the user chose, in strip order. Old saved names are mapped; nothing valid saved means the default. */
    public List<OverlayFields.Field> chosenFields() {
        List<OverlayFields.Field> out = OverlayFields.parse(settings.getString("overlay.rows", DEFAULT_ROWS));
        return out.isEmpty() ? OverlayFields.defaults() : out;
    }

    /** Saves the chosen field ids. A showing overlay is rebuilt, not hidden. */
    public void setRows(List<String> ids) {
        settings.set("overlay.rows", String.join(",", ids));
        settings.save();
        rebuildIfVisible();
    }

    /** Milliseconds between refreshes, 500 to 5000, default 1000. */
    public int intervalMs() { return (int) clamp(settings.getDouble("overlay.interval", 1000), 500, 5000); }

    public void setIntervalMs(int ms) {
        settings.set("overlay.interval", clamp(ms, 500, 5000));
        settings.save();
        rebuildIfVisible();
    }

    /** What the overlay itself costs, measured by the overlay: the average time per read and per draw. */
    public String selfCost() {
        long n = refreshes.get();
        // Through the table like every other line the interface prints: the numbers are data, the words are copy.
        if (n == 0) return com.dsx.i18n.T.t("overlay self-cost: no refresh has run yet");
        return com.dsx.i18n.T.fmt("overlay self-cost: {0} refreshes, sensor read {1} ms avg / {2} ms worst "
                        + "(off the UI thread), draw {3} ms avg / {4} ms worst (UI thread), interval {5} ms, "
                        + "{6} field(s)",
                n, String.format(java.util.Locale.ROOT, "%.2f", readNanosTotal.get() / 1e6 / n),
                String.format(java.util.Locale.ROOT, "%.2f", readNanosMax.get() / 1e6),
                String.format(java.util.Locale.ROOT, "%.3f", drawNanosTotal.get() / 1e6 / n),
                String.format(java.util.Locale.ROOT, "%.3f", drawNanosMax.get() / 1e6), intervalMs(), shown.size());
    }

    private void rebuildIfVisible() {
        if (!visible()) return;
        javafx.stage.Window w = stage.getOwner();
        Stage owner = w instanceof Stage s ? s : null;
        SensorHub hub = lastHub;
        hide();
        if (owner != null && hub != null) show(owner, hub);
    }

    public double scale() { return clamp(settings.getDouble("overlay.scale", 1.0), 0.7, 2.0); }

    public void setScale(double s) {
        settings.set("overlay.scale", clamp(s, 0.7, 2.0));
        settings.save();
        rebuildIfVisible();
    }

    public double opacity() { return clamp(settings.getDouble("overlay.opacity", 0.9), 0.25, 1.0); }

    public void setOpacity(double o) {
        settings.set("overlay.opacity", clamp(o, 0.25, 1.0));
        settings.save();
        if (stage != null) stage.setOpacity(opacity());
    }

    public boolean locked() { return settings.getBool("overlay.locked", true); }

    public void setLocked(boolean locked) {
        settings.set("overlay.locked", locked);
        settings.save();
        if (box != null) box.setMouseTransparent(locked);
    }

    private static double clamp(double v, double lo, double hi) { return Math.max(lo, Math.min(hi, v)); }

    private SensorHub lastHub;

    public void show(Stage owner, SensorHub hub) {
        lastHub = hub;
        if (visible()) { stage.toFront(); return; }
        double size = 13 * scale();
        shown.clear();
        shown.addAll(chosenFields());
        labels.clear();
        List<Label> nodes = new ArrayList<>();
        for (OverlayFields.Field f : shown) {
            Label l = new Label(com.dsx.i18n.T.t(f.label) + "  -");
            l.setStyle("-fx-text-fill: #e8ecf8; -fx-font-size: "
                    + String.format(java.util.Locale.ROOT, "%.1f", size)
                    + "px; -fx-font-family: 'Segoe UI', system-ui;");
            labels.add(l);
            nodes.add(l);
        }
        box = new VBox(2, nodes.toArray(new Label[0]));
        box.setPadding(new Insets(10, 14, 10, 14));
        box.setStyle("-fx-background-color: rgba(8,12,22,0.82); -fx-background-radius: 10;");

        stage = new Stage(StageStyle.TRANSPARENT);
        stage.initOwner(owner);
        stage.setAlwaysOnTop(true);
        stage.setTitle(T.t("RYXO overlay"));
        Scene scene = new Scene(box);
        scene.setFill(Color.TRANSPARENT);
        stage.setScene(scene);
        stage.setX(settings.getDouble("overlay.x", 40));
        stage.setY(settings.getDouble("overlay.y", 40));
        stage.setOpacity(opacity());

        final double[] drag = new double[2];
        box.setOnMousePressed(e -> { drag[0] = e.getSceneX(); drag[1] = e.getSceneY(); });
        box.setOnMouseDragged(e -> {
            if (locked()) return;
            stage.setX(e.getScreenX() - drag[0]);
            stage.setY(e.getScreenY() - drag[1]);
        });
        box.setOnMouseReleased(e -> {
            if (locked()) return;
            settings.set("overlay.x", stage.getX());
            settings.set("overlay.y", stage.getY());
            settings.save();
        });
        box.setMouseTransparent(locked());
        stage.show();

        tick = new Timeline(new KeyFrame(Duration.millis(intervalMs()), e -> refresh(hub)));
        tick.setCycleCount(Timeline.INDEFINITE);
        tick.play();
        refresh(hub);
    }

    /** Puts the strip back where it starts, for a user who dragged it somewhere they cannot find. */
    /**
     * Applies one game's own overlay profile: which rows, where, how big and how opaque.
     *
     * <p>The profile speaks in metric ids and the strip speaks in rows, so the two are mapped here, in one place, and
     * a metric the strip has no row for is dropped rather than shown as a row that does not exist. A corner anchor is
     * resolved against the screen the game is on when the profile names one, so the strip lands inside the picture
     * instead of on a second monitor.
     */
    public void applyProfile(com.dsx.hwmon.GameMonitorProfile profile, javafx.stage.Screen screen) {
        if (profile == null) return;
        java.util.List<String> kept = new java.util.ArrayList<>();
        for (OverlayFields.Field f : OverlayFields.ALL) {
            for (String metric : profile.metrics) {
                if (f.metrics.contains(metric) && !kept.contains(f.id)) kept.add(f.id);
            }
        }
        if (!kept.isEmpty()) setRows(kept);
        setScale(profile.scale);
        setOpacity(profile.opacity);

        javafx.geometry.Rectangle2D bounds = screen == null ? null : screen.getVisualBounds();
        double width = bounds == null ? 0 : bounds.getWidth();
        double height = bounds == null ? 0 : bounds.getHeight();
        double margin = Math.max(0, Math.max(profile.offsetX, profile.offsetY));
        double x = settings.getDouble("overlay.x", 40);
        double y = settings.getDouble("overlay.y", 40);
        switch (profile.anchor) {
            case TOP_LEFT -> { x = margin; y = margin; }
            case TOP_RIGHT -> { x = Math.max(0, width - 240 - margin); y = margin; }
            case BOTTOM_LEFT -> { x = margin; y = Math.max(0, height - 180 - margin); }
            case BOTTOM_RIGHT -> { x = Math.max(0, width - 240 - margin); y = Math.max(0, height - 180 - margin); }
            case CUSTOM -> { x = profile.offsetX; y = profile.offsetY; }
        }
        settings.set("overlay.x", x);
        settings.set("overlay.y", y);
        settings.save();
        if (visible()) {
            javafx.stage.Stage owner = stage.getOwner() instanceof javafx.stage.Stage s2 ? s2 : null;
            hide();
            if (owner != null) show(owner, lastHub);
        }
    }

    public void resetPosition() {
        settings.set("overlay.x", 40.0);
        settings.set("overlay.y", 40.0);
        settings.save();
        if (stage != null) { stage.setX(40); stage.setY(40); }
    }

    private void refresh(SensorHub hub) {
        if (!reading.compareAndSet(false, true)) return; // a read is still running: skip, never pile up
        final List<String> wanted = OverlayFields.metricsFor(shown);
        worker.execute(() -> {
            List<Reading> readings;
            long t0 = System.nanoTime();
            try {
                readings = hub.readOnly(wanted);
            } catch (Exception e) {
                Log.warn("overlay could not read the sensors: " + e.getMessage());
                reading.set(false);
                return;
            }
            long readNanos = System.nanoTime() - t0;
            readNanosTotal.addAndGet(readNanos);
            readNanosMax.accumulateAndGet(readNanos, Math::max);
            Platform.runLater(() -> {
                long d0 = System.nanoTime();
                draw(readings);
                long drawNanos = System.nanoTime() - d0;
                drawNanosTotal.addAndGet(drawNanos);
                drawNanosMax.accumulateAndGet(drawNanos, Math::max);
                refreshes.incrementAndGet();
                reading.set(false);
            });
        });
    }

    /**
     * Sets label text only for a line whose text changed. The strip carries a reason a person reads at a glance; the
     * full source-by-source reason is on the Hardware page. A line still too wide is broken at spaces rather than cut.
     */
    private void draw(List<Reading> readings) {
        StringBuilder all = new StringBuilder();
        for (int i = 0; i < shown.size() && i < labels.size(); i++) {
            String text = OverlayFields.stripLine(shown.get(i), readings);
            all.append(text).append('\n');
            String drawn = String.join("\n", OverlayFields.wrap(text, OverlayFields.LINE_CHARS));
            if (!drawn.equals(labels.get(i).getText())) labels.get(i).setText(drawn);
        }
        lastText = all.toString();
    }

    /** The lines currently on the strip, for tests and the evidence output. */
    public String currentText() { return lastText; }

    public void hide() {
        if (tick != null) { tick.stop(); tick = null; }
        reading.set(false);
        if (stage != null) { stage.hide(); stage = null; }
    }
}

