package com.dsx.ui;

import com.dsx.core.*;
import com.dsx.metrics.MetricsService;
import com.dsx.theme.ThemeEngine;
import com.dsx.widgets.WidgetHost;
import com.dsx.gaming.GamingMode;

/** Single wiring point for the application's services. */
public final class AppContext {
    private static AppContext instance;

    public final Settings settings;
    public final ThemeEngine themeEngine;
    public final MetricsService metrics;
    public final Notifications notifications;
    public final WidgetHost widgets;
    public final GamingMode gaming;

    public AppContext(Settings settings) {
        this.settings = settings;
        this.themeEngine = new ThemeEngine();
        this.metrics = new MetricsService();
        this.notifications = new Notifications();
        this.widgets = new WidgetHost(this);
        this.gaming = new GamingMode(settings, notifications);
    }

    public static void install(AppContext ctx) { instance = ctx; }

    public static AppContext get() { return instance; }
}
