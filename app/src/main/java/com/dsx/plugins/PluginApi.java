package com.dsx.plugins;

import com.dsx.metrics.Snapshot;
import javafx.scene.Node;

/** The interface a plugin implements. Deliberately small: a panel, settings, and read-only metrics. */
public interface PluginApi {
    String id();
    String name();
    String version();
    String description();

    /** Declared permissions, e.g. "metrics.read", "notifications.write", "files.read". */
    String[] permissions();

    void init(PluginContext context);

    /** The panel this plugin contributes, or null if it has no UI. */
    Node panel();

    default void dispose() { }

    interface PluginContext {
        String getSetting(String key, String def);
        void setSetting(String key, String value);
        Snapshot latestMetrics();
        void notify(String title, String text);
        String pluginDataDir();
    }
}
