package com.dsx.ui;

import com.dsx.core.*;
import com.dsx.metrics.MetricsService;
import com.dsx.theme.ThemeEngine;
import com.dsx.widgets.WidgetHost;
import com.dsx.gaming.GamingMode;
import com.dsx.automation.AutomationEngine;
import com.dsx.plugins.PluginManager;
import com.dsx.tools.ClipboardStore;
import com.dsx.tools.ClipboardWatcher;
import com.dsx.appskin.AppSkinEngine;

/** Single wiring point for the application's services. */
public final class AppContext {
    private static AppContext instance;

    public final Settings settings;
    public final ThemeEngine themeEngine;
    public final MetricsService metrics;
    public final Notifications notifications;
    public final WidgetHost widgets;
    public final GamingMode gaming;
    public final AutomationEngine automation;
    public final PluginManager plugins;
    public final ClipboardStore clipboard;
    /** One reader of the desktop's music player, shared by the desktop and by Lisa's music actions. */
    public final com.dsx.desktop.MediaSession media = new com.dsx.desktop.MediaSession();
    public final ClipboardWatcher clipboardWatcher;
    public final AppSkinEngine appSkins;
    public final com.dsx.gaming.SessionWatcher sessionWatcher;
    public final com.dsx.overlay.MonitorOverlay overlay;
    /** The hardware monitor: one sampler for every page, the overlay and the widgets. */
    public final com.dsx.hwmon.HardwareMonitor hwmon;
    public final com.dsx.gaming.RestartSupport.Self restartSelf;

    public AppContext(Settings settings) {
        this.settings = settings;
        this.themeEngine = new ThemeEngine();
        this.metrics = new MetricsService();
        this.notifications = new Notifications();
        this.widgets = new WidgetHost(this);
        this.gaming = new GamingMode(settings, notifications);
        this.automation = new AutomationEngine(settings, themeEngine, widgets, this.gaming, this.notifications);
        this.plugins = new PluginManager(settings, metrics, notifications);
        this.clipboard = ClipboardStore.open();
        this.appSkins = new AppSkinEngine();
        this.clipboardWatcher = new ClipboardWatcher(this.clipboard);
        this.clipboardWatcher.start();
        this.sessionWatcher = new com.dsx.gaming.SessionWatcher(sleptMs -> {
            java.util.List<com.dsx.gaming.GamingMode.ClosedApp> pending = this.gaming.pendingRestore();
            if (pending.isEmpty()) return;
            java.util.List<String> lines = this.gaming.restoreClosed();
            this.notifications.info("Back from sleep",
                    "The machine was asleep for about " + (sleptMs / 1000) + " s. " + String.join(" ", lines));
        });
        this.sessionWatcher.start();
        this.overlay = new com.dsx.overlay.MonitorOverlay(settings);
        this.hwmon = new com.dsx.hwmon.HardwareMonitor(settings);
        this.restartSelf = com.dsx.gaming.RestartSupport.registerSelf();
        // a game's own overlay profile is applied when its session starts, from the one place that knows both
        this.gaming.onGameStart(game -> {
            com.dsx.hwmon.GameMonitorProfile profile = this.hwmon.profileFor(game);
            if (profile != null) this.overlay.applyProfile(profile, javafx.stage.Screen.getPrimary());
        });
    }

    /** Things the app had to change on the way in, shown once at the top of the window. */
    public final java.util.List<String> notices = new java.util.ArrayList<>();

    public void notice(String text) {
        if (text != null && !text.isEmpty() && !notices.contains(text)) notices.add(text);
    }

    public static void install(AppContext ctx) { instance = ctx; }

    public static AppContext get() { return instance; }
}
