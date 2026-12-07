package com.dsx.core;

import java.util.LinkedHashMap;
import java.util.Map;

/** Runtime platform detection and the capability layer every OS-specific feature must ask first. */
public final class PlatformInfo {
    public enum Support { FULLY_SUPPORTED, PARTIALLY_SUPPORTED, EXPERIMENTAL, UNSUPPORTED }

    public static final String OS_NAME = System.getProperty("os.name", "unknown");
    public static final String OS_VERSION = System.getProperty("os.version", "");
    public static final String OS_ARCH = System.getProperty("os.arch", "");
    public static final String JAVA_VERSION = System.getProperty("java.version", "");
    public static final String JAVA_VENDOR = System.getProperty("java.vendor", "");

    public static final boolean WINDOWS = OS_NAME.toLowerCase().contains("win");
    public static final boolean LINUX = OS_NAME.toLowerCase().contains("linux");
    public static final boolean MAC = OS_NAME.toLowerCase().contains("mac");

    private static final Map<String, Support> caps = new LinkedHashMap<>();
    private static final Map<String, String> notes = new LinkedHashMap<>();

    private PlatformInfo() { }

    static {
        if (WINDOWS) {
            put("wallpaper.set", Support.FULLY_SUPPORTED, "SystemParametersInfo(SPI_SETDESKWALLPAPER) via JNA");
            put("wallpaper.perMonitor", Support.PARTIALLY_SUPPORTED, "Windows 8+ IDesktopWallpaper COM interface; not wired in this build");
            put("wallpaper.video", Support.EXPERIMENTAL, "needs a separate renderer process; disabled in this build");
            put("wallpaper.rotate", Support.FULLY_SUPPORTED, "scheduled by the app");
            put("taskbar.color", Support.PARTIALLY_SUPPORTED, "Windows 10 only; Windows 11 ignores most of it");
            put("taskbar.position", Support.PARTIALLY_SUPPORTED, "read-only on Windows 11");
            put("startMenu.replace", Support.UNSUPPORTED, "Windows blocks third-party Start menu replacement without shell patching; deliberately not attempted");
            put("explorer.contextMenu", Support.UNSUPPORTED, "requires shell extension registration; not attempted in this build");
            put("fullscreen.detect", Support.FULLY_SUPPORTED, "GetForegroundWindow plus monitor rect comparison via JNA");
            put("process.close", Support.FULLY_SUPPORTED, "graceful close only, deny-list enforced");
            put("sensors.temperature", Support.PARTIALLY_SUPPORTED, "depends on firmware exposing it through WMI");
        } else if (LINUX) {
            put("wallpaper.set", Support.PARTIALLY_SUPPORTED, "GNOME via gsettings; other desktops unsupported");
            put("wallpaper.perMonitor", Support.UNSUPPORTED, "no portable desktop API");
            put("wallpaper.video", Support.UNSUPPORTED, "no portable desktop API");
            put("wallpaper.rotate", Support.PARTIALLY_SUPPORTED, "scheduled by the app, GNOME only");
            put("taskbar.color", Support.UNSUPPORTED, "no portable API");
            put("taskbar.position", Support.UNSUPPORTED, "no portable API");
            put("startMenu.replace", Support.UNSUPPORTED, "no portable API");
            put("explorer.contextMenu", Support.UNSUPPORTED, "no portable API");
            put("fullscreen.detect", Support.PARTIALLY_SUPPORTED, "X11 EWMH fullscreen state only; not implemented in this build");
            put("process.close", Support.FULLY_SUPPORTED, "SIGTERM graceful close, deny-list enforced");
            put("sensors.temperature", Support.PARTIALLY_SUPPORTED, "reads hwmon when the kernel exposes it");
        } else if (MAC) {
            put("wallpaper.set", Support.UNSUPPORTED, "not implemented in this build");
            put("wallpaper.perMonitor", Support.UNSUPPORTED, "not implemented in this build");
            put("wallpaper.video", Support.UNSUPPORTED, "not implemented in this build");
            put("wallpaper.rotate", Support.UNSUPPORTED, "not implemented in this build");
            put("taskbar.color", Support.UNSUPPORTED, "no public API");
            put("taskbar.position", Support.UNSUPPORTED, "no public API");
            put("startMenu.replace", Support.UNSUPPORTED, "no public API");
            put("explorer.contextMenu", Support.UNSUPPORTED, "no public API");
            put("fullscreen.detect", Support.UNSUPPORTED, "not implemented in this build");
            put("process.close", Support.PARTIALLY_SUPPORTED, "SIGTERM, deny-list enforced");
            put("sensors.temperature", Support.UNSUPPORTED, "no public API");
        } else {
            for (String k : new String[]{"wallpaper.set", "wallpaper.perMonitor", "wallpaper.video", "wallpaper.rotate",
                    "taskbar.color", "taskbar.position", "startMenu.replace", "explorer.contextMenu",
                    "fullscreen.detect", "process.close", "sensors.temperature"}) {
                put(k, Support.UNSUPPORTED, "unknown platform");
            }
        }
        put("theme.engine", Support.FULLY_SUPPORTED, "in-app, all platforms");
        put("dashboard.metrics", Support.FULLY_SUPPORTED, "OSHI, all platforms");
        put("widgets.overlay", Support.FULLY_SUPPORTED, "JavaFX always-on-top windows, all platforms");
        put("gaming.profiles", Support.FULLY_SUPPORTED, "in-app, all platforms");
        put("automation.engine", Support.FULLY_SUPPORTED, "in-app, all platforms");
        put("plugins", Support.FULLY_SUPPORTED, "in-app, all platforms");
    }

    private static void put(String key, Support s, String note) { caps.put(key, s); notes.put(key, note); }

    public static Support capability(String key) { return caps.getOrDefault(key, Support.UNSUPPORTED); }

    public static String note(String key) { return notes.getOrDefault(key, "no information"); }

    public static Map<String, Support> all() { return new LinkedHashMap<>(caps); }

    public static String label(Support s) {
        switch (s) {
            case FULLY_SUPPORTED: return "Fully supported";
            case PARTIALLY_SUPPORTED: return "Partially supported";
            case EXPERIMENTAL: return "Experimental";
            default: return "Unsupported";
        }
    }

    public static String describe() {
        return OS_NAME + " " + OS_VERSION + " (" + OS_ARCH + "), Java " + JAVA_VERSION;
    }
}
