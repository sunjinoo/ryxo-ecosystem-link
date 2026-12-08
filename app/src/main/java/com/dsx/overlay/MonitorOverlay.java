package com.dsx.overlay;

import com.dsx.i18n.T;

import com.dsx.core.Settings;
import com.dsx.metrics.MetricsService;
import com.dsx.metrics.Snapshot;
import com.dsx.system.Sensors;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.stage.Stage;
import javafx.stage.StageStyle;

import java.util.List;

/**
 * The on-screen strip: the same measured numbers as the monitoring card, drawn in a small always-on-top window
 * the user can drag where he wants. It shows what the app can measure and names what it cannot. It draws over
 * windowed and borderless games; an exclusive-fullscreen game owns the whole display and no ordinary window can
 * appear over it, which the page says plainly instead of promising otherwise.
 */
public final class MonitorOverlay {

    private final Settings settings;
    private Stage stage;
    private final Label cpu = new Label("-");
    private final Label ram = new Label("-");
    private final Label net = new Label("-");
    private final Label temp = new Label("-");
    private final Label fan = new Label("-");
    private final Label fps = new Label();

    public MonitorOverlay(Settings settings) {
        this.settings = settings;
    }

    public boolean visible() { return stage != null && stage.isShowing(); }

    public void show(Stage owner, MetricsService metrics) {
        if (visible()) { stage.toFront(); return; }
        VBox box = new VBox(2, cpu, ram, net, temp, fan, fps);
        box.setPadding(new Insets(10, 14, 10, 14));
        box.setStyle("-fx-background-color: rgba(8,12,22,0.82); -fx-background-radius: 10;");
        for (Label l : new Label[]{cpu, ram, net, temp, fan}) {
            l.setStyle("-fx-text-fill: #e8ecf8; -fx-font-size: 13px; -fx-font-family: 'Segoe UI', system-ui;");
        }
        fps.setStyle("-fx-text-fill: #9aa6c4; -fx-font-size: 11px;");
        fps.setText(T.t("Frame rate: not measured - this app does not hook a game's renderer."));

        stage = new Stage(StageStyle.TRANSPARENT);
        stage.initOwner(owner);
        stage.setAlwaysOnTop(true);
        stage.setTitle(T.t("RYXO overlay"));
        Scene scene = new Scene(box);
        scene.setFill(Color.TRANSPARENT);
        stage.setScene(scene);
        stage.setX(settings.getDouble("overlay.x", 40));
        stage.setY(settings.getDouble("overlay.y", 40));
        final double[] drag = new double[2];
        box.setOnMousePressed(e -> { drag[0] = e.getSceneX(); drag[1] = e.getSceneY(); });
        box.setOnMouseDragged(e -> {
            stage.setX(e.getScreenX() - drag[0]);
            stage.setY(e.getScreenY() - drag[1]);
        });
        box.setOnMouseReleased(e -> {
            settings.set("overlay.x", stage.getX());
            settings.set("overlay.y", stage.getY());
            settings.save();
        });
        stage.show();

        metrics.addListener(s -> Platform.runLater(() -> update(s)));
        Snapshot now = metrics.latest();
        if (now != null) update(now);
    }

    private void update(Snapshot s) {
        cpu.setText(String.format("CPU  %.0f%%", s.cpuLoad));
        ram.setText(String.format("RAM  %.2f / %.2f GB",
                (s.ramTotal - s.ramAvailable) / 1073741824.0, s.ramTotal / 1073741824.0));
        net.setText(String.format("NET  %.0f / %.0f KB/s", s.netRxPerSec / 1024.0, s.netTxPerSec / 1024.0));
        temp.setText(s.cpuTemp == null ? "TEMP  not exposed by this platform" : String.format("TEMP  %.1f C", s.cpuTemp));
        List<Sensors.Reading> fans = Sensors.read().of("fan");
        fan.setText(fans.isEmpty() ? "FAN  not exposed by this platform"
                : "FAN  " + Math.round(fans.get(0).value) + " RPM");
    }

    public void hide() {
        if (stage != null) { stage.hide(); stage = null; }
    }
}
