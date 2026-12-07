package com.dsx.ui;

import com.dsx.core.*;
import com.dsx.metrics.MetricsService;
import com.dsx.theme.Theme;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.scene.image.Image;
import javafx.stage.Stage;

import java.nio.file.Path;

/** Application entry point: crash guard, logging, settings, theme, metrics, then the shell. */
public final class DsxApp extends Application {
    private static final String VERSION = "2.0.0";
    private static final String BUILD = "infinity-1";

    private Shell shell;
    private AppContext ctx;

    public static void main(String[] args) { launch(args); }

    public static String version() { return VERSION; }
    public static String build() { return BUILD; }

    @Override
    public void init() {
        CrashGuard.install();
        Path root = AppPaths.root();
        Log.init(AppPaths.logs());
        Log.info("DESKTOP STUDIO X " + VERSION + " (" + BUILD + ") starting on " + PlatformInfo.describe());
    }

    @Override
    public void start(Stage stage) {
        Settings settings = new Settings(AppPaths.settingsFile());
        settings.load();

        String forcedView = null;
        String forcedTheme = null;
        for (String a : getParameters().getRaw()) {
            if (a.startsWith("--view=")) forcedView = a.substring(7);
            if (a.startsWith("--theme=")) forcedTheme = a.substring(8);
            if (a.startsWith("--data=")) System.setProperty("dsx.home", a.substring(7));
        }
        if (forcedTheme != null) settings.set("ui.theme", forcedTheme);

        boolean crashedLastTime = settings.getBool("app.cleanExit", true) == false && settings.getBool("app.firstRunDone", false);
        if (crashedLastTime) {
            Log.warn("previous run did not exit cleanly - starting in safe mode (effects reduced, plugins off)");
            settings.set("ui.safeMode", true);
            settings.set("ui.reduceEffects", true);
        }
        settings.set("app.cleanExit", false);
        settings.set("app.firstRunDone", true);
        settings.save();

        ctx = new AppContext(settings);
        AppContext.install(ctx);

        ctx.themeEngine.setAppCss(cssUrl());
        ctx.themeEngine.setReduceEffects(settings.getBool("ui.reduceEffects", false));
        ctx.themeEngine.apply(settings.getString("ui.theme", "stealth-black"));

        shell = new Shell(ctx, stage);
        if (forcedView != null) shell.setStartOverride(forcedView);
        Scene scene = new Scene(shell, 1420, 900);
        ctx.themeEngine.register(scene);
        Theme t = ctx.themeEngine.current();
        shell.refreshThemeChips(t);

        stage.setTitle("DESKTOP STUDIO X - Infinity Edition " + VERSION);
        stage.setScene(scene);
        stage.setMinWidth(1080);
        stage.setMinHeight(700);
        stage.show();

        ctx.metrics.start(settings.getInt("metrics.intervalMs", 1000));
        ctx.notifications.success("Application started", "Running on " + PlatformInfo.describe());

        if (settings.getBool("ui.safeMode", false)) {
            ctx.notifications.warn("Safe mode is on", "The previous session ended unexpectedly. Effects are reduced and plugins stay off until you turn safe mode off in Settings.");
        }

        Log.info("window shown, theme=" + t.id);
        stage.setOnCloseRequest(e -> shutdown());
    }

    private String cssUrl() {
        try {
            java.net.URL u = DsxApp.class.getResource("/app.css");
            if (u != null) return u.toExternalForm();
        } catch (Exception ignored) { }
        return null;
    }

    private void shutdown() {
        try {
            Log.info("shutting down");
            ctx.metrics.stop();
            ctx.settings.set("app.cleanExit", true);
            ctx.settings.save();
            Log.info("clean exit recorded");
        } catch (Exception e) {
            Log.error("shutdown problem", e);
        }
    }

    @Override
    public void stop() { shutdown(); }
}
