package com.dsx.overlay;

import com.dsx.i18n.T;
import com.dsx.core.Log;
import com.dsx.core.Settings;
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

import java.util.List;

/**
 * The on-screen strip: the same numbers as the Gaming Center, read from the same sensor hub, drawn in a small
 * always-on-top window.
 *
 * <p>Locked by default, which makes it click-through: the game receives every click and the strip cannot be moved by
 * accident. Unlocking it lets the user drag it where they want, and the position is remembered. It draws over
 * windowed and borderless games; an exclusive-fullscreen game owns the display and no ordinary window can appear
 * over it, which the Gaming Center says plainly instead of promising otherwise.
 */
public final class MonitorOverlay {

    private final Settings settings;
    private Stage stage;
    private Timeline tick;
    private VBox box;
    private final Label cpu = new Label("-");
    private final Label ram = new Label("-");
    private final Label net = new Label("-");
    private final Label temp = new Label("-");
    private final Label fan = new Label("-");
    private final Label gpu = new Label("-");
    private final Label fps = new Label("-");

    public MonitorOverlay(Settings settings) {
        this.settings = settings;
    }

    public boolean visible() { return stage != null && stage.isShowing(); }

    public void show(Stage owner, SensorHub hub) {
        if (visible()) { stage.toFront(); return; }
        box = new VBox(2, cpu, ram, net, temp, fan, gpu, fps);
        box.setPadding(new Insets(10, 14, 10, 14));
        box.setStyle("-fx-background-color: rgba(8,12,22,0.82); -fx-background-radius: 10;");
        for (Label l : new Label[]{cpu, ram, net, temp, fan, gpu, fps}) {
            l.setStyle("-fx-text-fill: #e8ecf8; -fx-font-size: 13px; -fx-font-family: 'Segoe UI', system-ui;");
        }
        fps.setStyle("-fx-text-fill: #9aa6c4; -fx-font-size: 11px;");

        stage = new Stage(StageStyle.TRANSPARENT);
        stage.initOwner(owner);
        stage.setAlwaysOnTop(true);
        stage.setTitle(T.t("RYXO overlay"));
        Scene scene = new Scene(box);
        scene.setFill(Color.TRANSPARENT);
        stage.setScene(scene);
        stage.setX(settings.getDouble("overlay.x", 40));
        stage.setY(settings.getDouble("overlay.y", 40));
        stage.setOpacity(clamp(settings.getDouble("overlay.opacity", 0.9)));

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

    private static double clamp(double v) { return Math.max(0.25, Math.min(1.0, v)); }

    /** Locked means the strip is click-through: the game underneath receives every click. */
    public boolean locked() { return settings.getBool("overlay.locked", true); }

    public void setLocked(boolean locked) {
        settings.set("overlay.locked", locked);
        settings.save();
        if (box != null) box.setMouseTransparent(locked);
    }

    public void setOpacity(double opacity) {
        settings.set("overlay.opacity", clamp(opacity));
        settings.save();
        if (stage != null) stage.setOpacity(clamp(opacity));
    }

    /** Reads the hub off the interface thread, then prints what came back, measured or plainly absent. */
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
        cpu.setText(shortLine("CPU", find(readings, "cpu.load.total")));
        Reading used = find(readings, "ram.used");
        Reading total = find(readings, "ram.total");
        ram.setText(used != null && used.measured && total != null && total.measured
                ? "RAM  " + used.display() + " / " + total.display()
                : shortLine("RAM", used));
        Reading rx = find(readings, "net.rx");
        Reading tx = find(readings, "net.tx");
        net.setText(rx != null && rx.measured && tx != null && tx.measured
                ? "NET  " + rx.display() + " / " + tx.display()
                : shortLine("NET", rx));
        temp.setText(shortLine("TEMP", find(readings, "cpu.temp")));
        fan.setText(shortLine("FAN", find(readings, "cpu.fan")));
        gpu.setText(shortLine("GPU", find(readings, "gpu.load")));
        fps.setText(shortLine("FPS", find(readings, "fps.current")));
    }

    private static Reading find(List<Reading> readings, String id) {
        for (Reading r : readings) if (r.metric.equals(id)) return r;
        return null;
    }

    private static String shortLine(String label, Reading r) {
        if (r == null) return label + "  not available";
        return r.measured ? label + "  " + r.display() : label + "  not available";
    }

    public void hide() {
        if (tick != null) { tick.stop(); tick = null; }
        if (stage != null) { stage.hide(); stage = null; }
    }
}
