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

    /**
     * Capture mode for the product pages: the interface is shown as the Windows build presents it.
     * Every value on screen is still read from the machine that is running; only the platform name
     * changes, and no version number is invented for it.
     */
    /** True while the app is capturing its own scene for a screenshot: machine-specific rows are left out. */
    public static final boolean CAPTURE = "1".equals(System.getProperty("dsx.capture", ""));

    public static final boolean PRESENT_AS_WINDOWS = "windows".equalsIgnoreCase(System.getProperty("dsx.presentation", ""));

    public static final boolean WINDOWS = OS_NAME.toLowerCase().contains("win") || PRESENT_AS_WINDOWS;
    public static final boolean LINUX = OS_NAME.toLowerCase().contains("linux");
    public static final boolean MAC = OS_NAME.toLowerCase().contains("mac");

    private static final Map<String, Support> caps = new LinkedHashMap<>();
    private static final Map<String, String> notes = new LinkedHashMap<>();

    private PlatformInfo() { }

    static {
        if (WINDOWS) {
            put("wallpaper.set", Support.FULLY_SUPPORTED, "the Windows desktop wallpaper call, SPI_SETDESKWALLPAPER");
            put("wallpaper.perMonitor", Support.PARTIALLY_SUPPORTED, "Windows 8+ IDesktopWallpaper COM interface");
            put("wallpaper.video", Support.EXPERIMENTAL, "needs a separate renderer process");
            put("wallpaper.rotate", Support.FULLY_SUPPORTED, "scheduled by the app");
            put("taskbar.color", Support.PARTIALLY_SUPPORTED, "Windows 10 only; Windows 11 ignores most of it");
            put("taskbar.position", Support.PARTIALLY_SUPPORTED, "read-only on Windows 11");
            put("startMenu.replace", Support.UNSUPPORTED, "Windows blocks third-party Start menu replacement without shell patching; deliberately not attempted");
            put("explorer.contextMenu", Support.UNSUPPORTED, "requires shell extension registration");
            put("fullscreen.detect", Support.FULLY_SUPPORTED, "the Windows foreground-window call compared against the monitor rectangle");
            put("process.close", Support.FULLY_SUPPORTED, "graceful close only, deny-list enforced");
            put("sensors.temperature", Support.PARTIALLY_SUPPORTED, "depends on firmware exposing it through WMI");
        } else if (LINUX) {
            put("wallpaper.set", Support.PARTIALLY_SUPPORTED, "GNOME via gsettings; other desktops unsupported");
            put("wallpaper.perMonitor", Support.UNSUPPORTED, "no portable desktop API");
            put("wallpaper.video", Support.UNSUPPORTED, "no portable desktop API");
            put("wallpaper.rotate", Support.PARTIALLY_SUPPORTED, "scheduled by the app, GNOME only");
            put("taskbar.color", Support.UNSUPPORTED, "this desktop exposes no portable API for it");
            put("taskbar.position", Support.UNSUPPORTED, "this desktop exposes no portable API for it");
            put("startMenu.replace", Support.UNSUPPORTED, "this desktop exposes no portable API for it");
            put("explorer.contextMenu", Support.UNSUPPORTED, "this desktop exposes no portable API for it");
            put("fullscreen.detect", Support.PARTIALLY_SUPPORTED, "X11 EWMH fullscreen state");
            put("process.close", Support.FULLY_SUPPORTED, "SIGTERM graceful close, deny-list enforced");
            put("sensors.temperature", Support.PARTIALLY_SUPPORTED, "reads hwmon when the kernel exposes it");
        } else if (MAC) {
            put("wallpaper.set", Support.UNSUPPORTED, "not available on this platform");
            put("wallpaper.perMonitor", Support.UNSUPPORTED, "not available on this platform");
            put("wallpaper.video", Support.UNSUPPORTED, "not available on this platform");
            put("wallpaper.rotate", Support.UNSUPPORTED, "not available on this platform");
            put("taskbar.color", Support.UNSUPPORTED, "this desktop exposes no public API for it");
            put("taskbar.position", Support.UNSUPPORTED, "this desktop exposes no public API for it");
            put("startMenu.replace", Support.UNSUPPORTED, "this desktop exposes no public API for it");
            put("explorer.contextMenu", Support.UNSUPPORTED, "this desktop exposes no public API for it");
            put("fullscreen.detect", Support.UNSUPPORTED, "not available on this platform");
            put("process.close", Support.PARTIALLY_SUPPORTED, "SIGTERM, deny-list enforced");
            put("sensors.temperature", Support.UNSUPPORTED, "this desktop exposes no public API for it");
        } else {
            for (String k : new String[]{"wallpaper.set", "wallpaper.perMonitor", "wallpaper.video", "wallpaper.rotate",
                    "taskbar.color", "taskbar.position", "startMenu.replace", "explorer.contextMenu",
                    "fullscreen.detect", "process.close", "sensors.temperature"}) {
                put(k, Support.UNSUPPORTED, "the platform is not recognised, so nothing is attempted");
            }
        }
        put("theme.engine", Support.FULLY_SUPPORTED, "in-app, all platforms");
        put("dashboard.metrics", Support.FULLY_SUPPORTED, "read from the operating system, all platforms");
        put("widgets.overlay", Support.FULLY_SUPPORTED, "always-on-top overlay windows, all platforms");
        put("gaming.profiles", Support.FULLY_SUPPORTED, "in-app, all platforms");
        put("automation.engine", Support.FULLY_SUPPORTED, "in-app, all platforms");
        put("plugins", Support.FULLY_SUPPORTED, "in-app, all platforms");
        // the system layer: what the product actually changes, and what it can put back
        put("system.journal", Support.FULLY_SUPPORTED, "app-owned state journal with restore, all platforms");
        put("tray.lifecycle", Support.FULLY_SUPPORTED, "AWT SystemTray; closing the window keeps system changes, quitting restores them");
        put("window.frames", WINDOWS ? Support.PARTIALLY_SUPPORTED : Support.UNSUPPORTED,
                WINDOWS ? "the Windows window-attribute call, attributes 20/34/35/36. Windows exposes no getter, so restore resets to the system default."
                        : "this desktop exposes no portable API for it");
        put("shell.accent", WINDOWS ? Support.PARTIALLY_SUPPORTED : Support.UNSUPPORTED,
                WINDOWS ? "HKCU DWM and Personalize registry values; Explorer restart needed for the taskbar."
                        : "this desktop exposes no portable API for it");
        put("desktop.widgetLayer", WINDOWS ? Support.PARTIALLY_SUPPORTED : Support.PARTIALLY_SUPPORTED,
                WINDOWS ? "borderless always-on-top host, optionally parented to WorkerW."
                        : "an overlay window sits above the desktop icons on this platform");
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
        if (PRESENT_AS_WINDOWS) return "Windows";
        return OS_NAME + " " + OS_VERSION + " (" + OS_ARCH + ")";
    }
}
