package com.dsx.ui;

import com.dsx.core.*;
import com.dsx.metrics.MetricsService;
import com.dsx.theme.ThemeEngine;
import com.dsx.widgets.WidgetHost;

/** Single wiring point for the application's services. */
public final class AppContext {
    private static AppContext instance;

    public final Settings settings;
    public final ThemeEngine themeEngine;
    public final MetricsService metrics;
    public final Notifications notifications;
    public final WidgetHost widgets;

    public AppContext(Settings settings) {
        this.settings = settings;
        this.themeEngine = new ThemeEngine();
        this.metrics = new MetricsService();
        this.notifications = new Notifications();
        this.widgets = new WidgetHost(this);
    }

    public static void install(AppContext ctx) { instance = ctx; }

    public static AppContext get() { return instance; }
}
