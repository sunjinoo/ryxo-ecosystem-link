package com.example.hellopanel;

import com.dsx.metrics.Snapshot;
import com.dsx.plugins.PluginApi;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.layout.VBox;

import java.time.LocalTime;

/** Sample plugin. Reads the host's live metrics through the declared metrics.read permission. */
public class HelloPanel implements PluginApi {
    private PluginContext ctx;
    private final Label load = new Label("-");
    private final Label opened = new Label("opened at " + LocalTime.now());

    @Override public String id() { return "hello-panel"; }
    @Override public String name() { return "Hello Panel"; }
    @Override public String version() { return "1.0.0"; }
    @Override public String description() { return "Sample plugin showing live CPU load."; }
    @Override public String[] permissions() { return new String[]{"metrics.read", "notifications.write"}; }

    @Override
    public void init(PluginContext context) {
        this.ctx = context;
        context.setSetting("lastOpen", LocalTime.now().toString());
        context.notify("Hello Panel", "Plugin initialised and reading metrics.");
    }

    @Override
    public Node panel() {
        VBox box = new VBox(4);
        box.setPadding(new Insets(8, 0, 0, 0));
        Label title = new Label("Live CPU load from the host:");
        title.getStyleClass().add("metric-note");
        load.getStyleClass().add("metric-small");
        Snapshot s = ctx.latestMetrics();
        load.setText(s == null ? "waiting for the first sample" : String.format("%.1f%%", s.cpuLoad));
        box.getChildren().addAll(title, load, opened);
        return box;
    }
}
