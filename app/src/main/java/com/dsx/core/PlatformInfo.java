package com.dsx.core;

import com.dsx.i18n.T;

import java.util.LinkedHashMap;
import java.util.Map;

/** Runtime platform detection and the capability layer every OS-specific feature must ask first. */
public final class PlatformInfo {
    public enum Support { FULLY_SUPPORTED, PARTIALLY_SUPPORTED, EXPERIMENTAL, UNSUPPORTED }

    public static final String OS_NAME = System.getProperty("os.name", "unknown");
    public static final String OS_VERSION = System.getProperty("os.version", "");
    public static final String OS_ARCH = System.getProperty("os.arch", "");

    /**
     * The operating system as the machine names itself, for anything a person reads.
     *
     * <p>java's os.name is not that name. A JDK older than the Windows build it runs on maps an unknown build number
     * to the last name it knows, which is why the .20 build printed "Windows Server 2022 10.0" on a Windows Server
     * 2025 machine (build 26100). The product name, the display version and the build come from the registry, which
     * the machine itself maintains, and the year in a Server name is taken from the build number rather than trusted
     * to a string that older builds leave stale. Falls back to os.name and os.version when the registry cannot be
     * read, so nothing that worked before depends on this.
     */
    public static synchronized String osDisplay() {
        if (osDisplay != null) return osDisplay;
        String fallback = OS_NAME + " " + OS_VERSION;
        osDisplay = WINDOWS ? windowsDisplay(fallback) : fallback;
        return osDisplay;
    }

    private static String osDisplay;

    private static String windowsDisplay(String fallback) {
        try {
            Process p = new ProcessBuilder("reg", "query", "HKLM\\SOFTWARE\\Microsoft\\Windows NT\\CurrentVersion")
                    .redirectErrorStream(true).start();
            StringBuilder text = new StringBuilder();
            try (java.io.BufferedReader r = new java.io.BufferedReader(
                    new java.io.InputStreamReader(p.getInputStream(), java.nio.charset.StandardCharsets.UTF_8))) {
                String line;
                while ((line = r.readLine()) != null) text.append(line).append('\n');
            }
            p.waitFor();
            return fromRegistryText(text.toString(), fallback);
        } catch (Throwable t) {
            return fallback;
        }
    }

    /** The display name from the text of `reg query ...\CurrentVersion`, so the parsing is checkable off Windows. */
    static String fromRegistryText(String text, String fallback) {
        String product = regValue(text, "ProductName");
        String version = regValue(text, "DisplayVersion");
        String build = regValue(text, "CurrentBuild");
        String ubr = regValue(text, "UBR");
        if (product.isEmpty()) return fallback;
        int number = -1;
        try {
            if (!build.isEmpty()) number = Integer.parseInt(build.trim());
        } catch (NumberFormatException ignored) {
            // an unreadable build leaves the product name as the machine reports it
        }
        if (product.toLowerCase(java.util.Locale.ROOT).contains("server")) {
            // The year in a Server name is the build: 26100 is 2025, 20348 is 2022, 17763 is 2019. The stored name is
            // stale on builds the release it was written for never knew, which is the bug this replaces.
            if (number >= 26100) product = "Windows Server 2025";
            else if (number >= 20348) product = "Windows Server 2022";
            else if (number >= 17763) product = "Windows Server 2019";
        } else if (number >= 22000 && product.startsWith("Windows 10")) {
            // Windows 11 still stores ProductName as "Windows 10"; the build is the only thing that says otherwise.
            product = "Windows 11";
        }
        StringBuilder out = new StringBuilder(product);
        if (!version.isEmpty()) out.append(' ').append(version);
        if (!build.isEmpty()) {
            out.append(" build ").append(build);
            // UBR is stored as a REG_DWORD, which reg query prints as hex: 0x6ce is 1742.
            if (!ubr.isEmpty()) {
                String patch = ubr;
                try {
                    if (patch.toLowerCase(java.util.Locale.ROOT).startsWith("0x")) {
                        patch = Integer.toString(Integer.parseInt(patch.substring(2), 16));
                    }
                } catch (NumberFormatException ignored) {
                    // leave it as printed rather than inventing a number
                }
                out.append('.').append(patch);
            }
        }
        return out.toString();
    }

    private static String regValue(String text, String name) {
        for (String line : text.split("\n")) {
            String t = line.trim();
            if (!t.startsWith(name)) continue;
            String[] parts = t.split("\\s{2,}");
            if (parts.length >= 3) return parts[parts.length - 1].trim();
        }
        return "";
    }
    public static final String JAVA_VERSION = System.getProperty("java.version", "");
    public static final String JAVA_VENDOR = System.getProperty("java.vendor", "");

    /**
     * Capture mode for the product pages: the interface is shown as the Windows build presents it.
     * Every value on screen is still read from the machine that is running; only the platform name
     * changes, and no version number is invented for it.
     */
    /** True while the app is capturing its own scene for a screenshot: machine-specific rows are left out. */
    public static final boolean CAPTURE = "1".equals(com.dsx.core.BuildFlags.testProperty("dsx.capture", ""));

    public static final boolean PRESENT_AS_WINDOWS = "windows".equalsIgnoreCase(com.dsx.core.BuildFlags.testProperty("dsx.presentation", ""));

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
        // the system layer: what the product actually changes, and what it can put back
        put("system.journal", Support.FULLY_SUPPORTED, "app-owned state journal with restore, all platforms");
        put("tray.lifecycle", Support.FULLY_SUPPORTED, "AWT SystemTray; closing the window keeps system changes, quitting restores them");
        // What is actually built: the frame RYXO draws around its own windows, on every platform. The description used to
        // claim "the Windows window-attribute call, attributes 20/34/35/36", which is a DWM call that appears nowhere in
        // this source - the only dwmapi entry point bound here is DwmIsCompositionEnabled. Framing other applications'
        // windows would need that call, and injection is ruled out by the recorded decision, so the honest state is: our
        // own frames everywhere, other applications' frames nowhere.
        put("window.frames", Support.FULLY_SUPPORTED,
                "the frame, title bar and corner geometry RYXO draws around its own windows, all platforms; other "
                        + "applications keep their own frames, and restyling those would need a DWM attribute call this "
                        + "build does not make");
        put("shell.accent", WINDOWS ? Support.PARTIALLY_SUPPORTED : Support.UNSUPPORTED,
                WINDOWS ? "HKCU DWM and Personalize registry values; Explorer restart needed for the taskbar."
                        : "this desktop exposes no portable API for it");
        put("desktop.widgetLayer", WINDOWS ? Support.PARTIALLY_SUPPORTED : Support.PARTIALLY_SUPPORTED,
                WINDOWS ? "borderless always-on-top host, optionally parented to WorkerW."
                        : "an overlay window sits above the desktop icons on this platform");
    }

    private static void put(String key, Support s, String note) { caps.put(key, s); notes.put(key, note); }

    public static Support capability(String key) { return caps.getOrDefault(key, Support.UNSUPPORTED); }

    public static String note(String key) { return T.t(notes.getOrDefault(key, "no information")); }

    public static Map<String, Support> all() { return new LinkedHashMap<>(caps); }

    public static String label(Support s) {
        switch (s) {
            // Through the table: the word is copy and it sits in front of a translated sentence on the system page,
            // so an English word there reads as a half-translated row.
            case FULLY_SUPPORTED: return T.t("Fully supported");
            case PARTIALLY_SUPPORTED: return T.t("Partially supported");
            case EXPERIMENTAL: return T.t("Experimental");
            default: return T.t("Unsupported");
        }
    }

    public static String describe() {
        if (PRESENT_AS_WINDOWS) return "Windows";
        return osDisplay() + " (" + OS_ARCH + ")";
    }
}
