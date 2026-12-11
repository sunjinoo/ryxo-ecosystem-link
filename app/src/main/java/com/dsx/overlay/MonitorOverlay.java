package com.dsx.overlay;

import com.dsx.core.Log;
import com.dsx.core.Settings;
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

    /** One row of the strip: an id the settings name, a short label, and the readings behind it. */
    public static final class Row {
        public final String id;
        public final String label;
        Row(String id, String label) { this.id = id; this.label = label; }
    }

    /** Every row the strip can show, in the order it shows them. A row not chosen is simply not drawn. */
    public static final List<Row> ROWS = List.of(
            new Row("cpu", "CPU"), new Row("ram", "RAM"), new Row("net", "NET"),
            new Row("temp", "TEMP"), new Row("fan", "FAN"), new Row("gpu", "GPU"), new Row("fps", "FPS"));

    public static final String DEFAULT_ROWS = "cpu,ram,net,temp,fan,gpu,fps";

    private final Settings settings;
    private Stage stage;
    private Timeline tick;
    private VBox box;
    private final List<Row> shown = new ArrayList<>();
    private final List<Label> labels = new ArrayList<>();

    public MonitorOverlay(Settings settings) {
        this.settings = settings;
    }

    public boolean visible() { return stage != null && stage.isShowing(); }

    /** The rows the user chose, in strip order, with an unknown name dropped rather than guessed at. */
    public List<Row> chosenRows() {
        List<String> wanted = Arrays.asList(settings.getString("overlay.rows", DEFAULT_ROWS).split(","));
        List<Row> out = new ArrayList<>();
        for (Row r : ROWS) if (wanted.contains(r.id)) out.add(r);
        return out.isEmpty() ? ROWS : out;
    }

    public void setRows(List<String> ids) {
        settings.set("overlay.rows", String.join(",", ids));
        settings.save();
        if (visible()) { hide(); }
    }

    public double scale() { return clamp(settings.getDouble("overlay.scale", 1.0), 0.7, 2.0); }

    public void setScale(double s) {
        settings.set("overlay.scale", clamp(s, 0.7, 2.0));
        settings.save();
        if (visible()) { hide(); }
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
        shown.addAll(chosenRows());
        labels.clear();
        List<Label> nodes = new ArrayList<>();
        for (Row r : shown) {
            Label l = new Label(r.label + "  -");
            l.setStyle("-fx-text-fill: " + (r.id.equals("fps") ? "#9aa6c4" : "#e8ecf8") + "; -fx-font-size: "
                    + String.format(java.util.Locale.ROOT, "%.1f", r.id.equals("fps") ? size - 2 : size)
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

        tick = new Timeline(new KeyFrame(Duration.millis(1500), e -> refresh(hub)));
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
        java.util.List<String> rows = new java.util.ArrayList<>();
        for (String metric : profile.metrics) rows.add(rowFor(metric));
        java.util.List<String> kept = new java.util.ArrayList<>();
        for (Row r : ROWS) if (rows.contains(r.id) && !kept.contains(r.id)) kept.add(r.id);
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

    /** The strip row a metric belongs to, or the metric id itself when the strip has no row for it. */
    static String rowFor(String metricId) {
        if (metricId == null) return "";
        if (metricId.startsWith("fps.") || metricId.startsWith("frametime.")) return "fps";
        if (metricId.startsWith("cpu.temp")) return "temp";
        if (metricId.startsWith("cpu.fan")) return "fan";
        if (metricId.startsWith("cpu.")) return "cpu";
        if (metricId.startsWith("ram.")) return "ram";
        if (metricId.startsWith("net.")) return "net";
        if (metricId.startsWith("gpu.")) return "gpu";
        return metricId;
    }

    public void resetPosition() {
        settings.set("overlay.x", 40.0);
        settings.set("overlay.y", 40.0);
        settings.save();
        if (stage != null) { stage.setX(40); stage.setY(40); }
    }

    private void refresh(SensorHub hub) {
        Thread t = new Thread(() -> {
            List<Reading> readings;
            try {
                readings = hub.read();
            } catch (Exception e) {
                Log.warn("overlay could not read the sensors: " + e.getMessage());
                return;
            }
            Platform.runLater(() -> draw(readings));
        }, "ryxo-overlay-sensors");
        t.setDaemon(true);
        t.start();
    }

    private void draw(List<Reading> readings) {
        for (int i = 0; i < shown.size() && i < labels.size(); i++) {
            labels.get(i).setText(text(shown.get(i).id, readings));
        }
    }

    private String text(String rowId, List<Reading> readings) {
        switch (rowId) {
            case "cpu": return "CPU  " + value(readings, "cpu.load.total");
            case "ram": {
                Reading used = find(readings, "ram.used");
                Reading total = find(readings, "ram.total");
                if (used != null && used.measured && total != null && total.measured) {
                    return "RAM  " + used.display() + " / " + total.display();
                }
                return "RAM  " + T.t("not available");
            }
            case "net": {
                Reading rx = find(readings, "net.rx");
                Reading tx = find(readings, "net.tx");
                if (rx != null && rx.measured && tx != null && tx.measured) {
                    return "NET  " + rx.display() + " / " + tx.display();
                }
                return "NET  " + T.t("not available");
            }
            case "temp": return "TEMP  " + value(readings, "cpu.temp");
            case "fan": return "FAN  " + value(readings, "cpu.fan");
            case "gpu": return "GPU  " + value(readings, "gpu.load");
            case "fps": return "FPS  " + value(readings, "fps.current");
            default: return rowId + "  " + T.t("not available");
        }
    }

    private static String value(List<Reading> readings, String id) {
        Reading r = find(readings, id);
        if (r == null || !r.measured) return T.t("not available");
        return r.display();
    }

    private static Reading find(List<Reading> readings, String id) {
        for (Reading r : readings) if (r.metric.equals(id)) return r;
        return null;
    }

    public void hide() {
        if (tick != null) { tick.stop(); tick = null; }
        if (stage != null) { stage.hide(); stage = null; }
    }
}

