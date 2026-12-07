package com.dsx.core;

import java.nio.file.*;

/** Where the app keeps its data, per OS. Portable mode wins if a "data" folder sits next to the app. */
public final class AppPaths {
    private static Path root;

    private AppPaths() { }

    public static synchronized Path root() {
        if (root != null) return root;
        Path portable = Paths.get(System.getProperty("dsx.home", ""), "data");
        if (Files.isDirectory(portable) || System.getProperty("dsx.home") != null) {
            root = portable.toAbsolutePath();
        } else {
            String os = System.getProperty("os.name", "").toLowerCase();
            if (os.contains("win")) {
                String appData = System.getenv("APPDATA");
                root = Paths.get(appData == null ? System.getProperty("user.home") : appData, "DesktopStudioX");
            } else if (os.contains("mac")) {
                root = Paths.get(System.getProperty("user.home"), "Library", "Application Support", "DesktopStudioX");
            } else {
                String xdg = System.getenv("XDG_CONFIG_HOME");
                root = Paths.get(xdg == null ? System.getProperty("user.home") + "/.config" : xdg, "desktopstudiox");
            }
        }
        try { Files.createDirectories(root); } catch (Exception ignored) { }
        return root;
    }

    public static Path logs() { return root().resolve("logs"); }
    public static Path themes() { return root().resolve("themes"); }
    public static Path backups() { return root().resolve("backups"); }
    public static Path plugins() { return root().resolve("plugins"); }
    public static Path settingsFile() { return root().resolve("settings.json"); }
    public static Path runtimeDir() { return root().resolve("runtime"); }
}
