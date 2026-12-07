package com.dsx.ui.views;

import com.dsx.core.*;
import com.dsx.ui.AppContext;
import com.dsx.ui.Shell;
import com.dsx.ui.View;
import com.dsx.ui.components.Card;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.*;

import java.awt.Desktop;
import java.util.List;

/** Application settings, restore points and data locations. Everything here writes through to disk. */
public final class SettingsView implements View {
    private final AppContext ctx;
    private final Shell shell;
    private final ScrollPane root = new ScrollPane();
    private final VBox content = new VBox(14);
    private final VBox restoreList = new VBox(6);
    private boolean built;

    public SettingsView(AppContext ctx, Shell shell) {
        this.ctx = ctx;
        this.shell = shell;
        root.setFitToWidth(true);
        content.setPadding(new Insets(18, 20, 26, 20));
        root.setContent(content);
    }

    @Override public String id() { return "settings"; }
    @Override public String title() { return "Settings"; }
    @Override public Node node() { return root; }

    @Override
    public void onShow() {
        if (!built) build();
        refreshRestorePoints();
    }

    private void build() {
        built = true;
        VBox titles = new VBox(2);
        Label t = new Label("Settings");
        t.getStyleClass().add("section-title");
        Label sub = new Label("Saved to " + AppPaths.settingsFile());
        sub.getStyleClass().add("section-sub");
        titles.getChildren().addAll(t, sub);

        content.getChildren().addAll(titles, performanceCard(), storageCard(), restoreCard(), dangerCard());
    }

    private Card performanceCard() {
        Card c = new Card("PERFORMANCE AND APPEARANCE").withAccentBar();

        CheckBox effects = new CheckBox("Reduce visual effects (disables glow and heavy shadows)");
        effects.setSelected(ctx.themeEngine.reduceEffects());
        effects.setOnAction(e -> {
            ctx.themeEngine.setReduceEffects(effects.isSelected());
            ctx.settings.set("ui.reduceEffects", effects.isSelected());
            ctx.settings.save();
            shell.refreshThemeChips(ctx.themeEngine.current());
        });

        CheckBox safe = new CheckBox("Safe mode (starts with reduced effects and no plugins)");
        safe.setSelected(ctx.settings.getBool("ui.safeMode", false));
        safe.setOnAction(e -> {
            ctx.settings.set("ui.safeMode", safe.isSelected());
            ctx.settings.save();
            ctx.notifications.info("Safe mode " + (safe.isSelected() ? "on" : "off"), "Applies the next time the application starts.");
        });

        Label intervalLabel = new Label();
        intervalLabel.getStyleClass().add("metric-note");
        Slider interval = new Slider(500, 5000, ctx.settings.getInt("metrics.intervalMs", 1000));
        interval.setShowTickLabels(true);
        interval.setMajorTickUnit(1000);
        interval.setBlockIncrement(250);
        intervalLabel.setText("Sampling interval: " + ctx.settings.getInt("metrics.intervalMs", 1000) + " ms");
        interval.valueProperty().addListener((o, a, b) -> {
            int ms = (int) Math.round(b.doubleValue() / 100.0) * 100;
            intervalLabel.setText("Sampling interval: " + ms + " ms");
            ctx.settings.set("metrics.intervalMs", ms);
            ctx.settings.save();
            ctx.metrics.start(ms);
        });

        VBox box = new VBox(10, effects, safe, intervalLabel, interval);
        c.setBody(box);
        return c;
    }

    private Card storageCard() {
        Card c = new Card("DATA AND LOGS").withAccentBar();
        Label path = new Label(AppPaths.root().toString());
        path.getStyleClass().add("metric-note");
        path.setWrapText(true);
        Label logPath = new Label("Log file: " + AppPaths.logs().resolve("desktopstudiox.log"));
        logPath.getStyleClass().add("metric-note");
        logPath.setWrapText(true);

        Button openData = new Button("Open data folder");
        openData.getStyleClass().add("ghost-button");
        openData.setOnAction(e -> openPath(AppPaths.root()));
        Button openLogs = new Button("Open log folder");
        openLogs.getStyleClass().add("ghost-button");
        openLogs.setOnAction(e -> openPath(AppPaths.logs()));

        HBox row = new HBox(8, openData, openLogs);
        VBox box = new VBox(8, path, logPath, row);
        c.setBody(box);
        return c;
    }

    private Card restoreCard() {
        Card c = new Card("RESTORE POINTS").withAccentBar();
        Label hint = new Label("A restore point copies your settings and user themes so a bad change can be undone.");
        hint.getStyleClass().add("metric-note");
        hint.setWrapText(true);
        Button create = new Button("Create restore point");
        create.getStyleClass().add("primary-button");
        create.setOnAction(e -> {
            try {
                BackupService.Point p = BackupService.create("manual");
                ctx.notifications.success("Restore point created", p.id);
                refreshRestorePoints();
            } catch (Exception ex) {
                Log.error("restore point failed", ex);
                ctx.notifications.error("Restore point failed", Log.describe(ex));
            }
        });
        VBox box = new VBox(8, hint, create, restoreList);
        c.setBody(box);
        return c;
    }

    private void refreshRestorePoints() {
        restoreList.getChildren().clear();
        List<BackupService.Point> points = BackupService.list();
        if (points.isEmpty()) {
            Label l = new Label("No restore points yet.");
            l.getStyleClass().add("metric-note");
            restoreList.getChildren().add(l);
            return;
        }
        for (BackupService.Point p : points) {
            HBox row = new HBox(10);
            row.setAlignment(Pos.CENTER_LEFT);
            Label l = new Label(p.describe());
            l.getStyleClass().add("metric-note");
            Button restore = new Button("Restore");
            restore.getStyleClass().add("ghost-button");
            restore.setOnAction(e -> {
                boolean ok = BackupService.restore(p);
                if (ok) {
                    ctx.notifications.success("Restored", "Settings and themes restored from " + p.id + ". Restart the application to load them.");
                } else {
                    ctx.notifications.error("Restore failed", "See the log for details.");
                }
            });
            row.getChildren().addAll(l, restore);
            restoreList.getChildren().add(row);
        }
    }

    private Card dangerCard() {
        Card c = new Card("RESET").withAccentBar();
        Label hint = new Label("Resets every setting to its default. Themes you saved and restore points are kept.");
        hint.getStyleClass().add("metric-note");
        hint.setWrapText(true);
        Button reset = new Button("Reset settings to defaults");
        reset.getStyleClass().addAll("ghost-button", "danger-button");
        reset.setOnAction(e -> {
            Alert a = new Alert(Alert.AlertType.CONFIRMATION,
                    "Reset all settings to their defaults? The application will restart to apply them.",
                    ButtonType.CANCEL, ButtonType.OK);
            a.initOwner(shell.stage());
            a.setHeaderText("Reset settings");
            a.showAndWait().ifPresent(bt -> {
                if (bt != ButtonType.OK) return;
                try {
                    BackupService.create("before-reset");
                    java.nio.file.Files.deleteIfExists(AppPaths.settingsFile());
                    ctx.notifications.success("Settings reset", "Restart the application to load the defaults.");
                } catch (Exception ex) {
                    Log.error("reset failed", ex);
                }
            });
        });
        c.setBody(new VBox(8, hint, reset));
        return c;
    }

    private void openPath(java.nio.file.Path p) {
        try {
            if (Desktop.isDesktopSupported()) Desktop.getDesktop().open(p.toFile());
            else ctx.notifications.warn("Cannot open folder", "This platform has no desktop integration for opening folders.");
        } catch (Exception e) {
            ctx.notifications.warn("Cannot open folder", p.toString());
        }
    }
}
