package com.dsx.core;

import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Start-with-the-system, done per OS with the mechanism that OS actually reads:
 *
 *   Windows  a .cmd in %APPDATA%\Microsoft\Windows\Start Menu\Programs\Startup (the Startup folder the shell runs)
 *   Linux    a freedesktop autostart entry in $XDG_CONFIG_HOME/autostart (GNOME, KDE, XFCE, Cinnamon all read it)
 *   macOS    a LaunchAgent plist in ~/Library/LaunchAgents loaded with launchctl
 *
 * Every call writes or deletes a real file and reads it back. Nothing here reports success it did not observe.
 */
public final class Autostart {

    public static final class Result {
        public final boolean ok;
        public final String message;
        public final Path path;
        public Result(boolean ok, String message, Path path) { this.ok = ok; this.message = message; this.path = path; }
    }

    private Autostart() { }

    public static String method() {
        if (PlatformInfo.WINDOWS) return "Startup folder entry";
        if (PlatformInfo.MAC) return "LaunchAgent";
        if (PlatformInfo.LINUX) return "freedesktop autostart entry";
        return "unsupported on this platform";
    }

    public static Path entryPath() {
        if (PlatformInfo.WINDOWS) {
            String appData = System.getenv("APPDATA");
            String base = appData == null ? System.getProperty("user.home") : appData;
            return Paths.get(base, "Microsoft", "Windows", "Start Menu", "Programs", "Startup", "DesktopStudioX.cmd");
        }
        if (PlatformInfo.MAC) {
            return Paths.get(System.getProperty("user.home"), "Library", "LaunchAgents", "com.desktopstudiox.app.plist");
        }
        String xdg = System.getenv("XDG_CONFIG_HOME");
        String base = xdg == null ? System.getProperty("user.home") + "/.config" : xdg;
        return Paths.get(base, "autostart", "desktop-studio-x.desktop");
    }

    public static boolean enabled() {
        return Files.isRegularFile(entryPath());
    }

    /** The command the OS should run at login. The launcher script can set dsx.launchCommand to make it exact. */
    public static String launchCommand() {
        String explicit = System.getProperty("dsx.launchCommand");
        if (explicit != null && !explicit.isBlank()) return explicit;
        try {
            ProcessHandle.Info info = ProcessHandle.current().info();
            String cmd = info.command().orElse("");
            String[] argv = info.arguments().orElse(new String[0]);
            StringBuilder sb = new StringBuilder(quoteIfNeeded(cmd));
            for (String a : argv) {
                if (a.startsWith("--snapshot") || a.startsWith("--view=") || a.startsWith("--exit-after")) continue;
                sb.append(' ').append(quoteIfNeeded(a));
            }
            if (sb.length() > 0) return sb.toString();
        } catch (Throwable ignored) {
        }
        return quoteIfNeeded(System.getProperty("java.home") + "/bin/java");
    }

    private static String quoteIfNeeded(String s) {
        if (s == null) return "";
        return s.contains(" ") && !s.startsWith("\"") ? "\"" + s + "\"" : s;
    }

    public static Result enable() {
        Path p = entryPath();
        String cmd = launchCommand();
        try {
            Files.createDirectories(p.getParent());
            if (PlatformInfo.WINDOWS) {
                List<String> lines = new ArrayList<>(Arrays.asList(
                        "@echo off",
                        "rem DESKTOP STUDIO X - written by the app's Start with system setting",
                        "start \"\" " + cmd + " --tray"));
                Files.write(p, lines, StandardCharsets.UTF_8);
            } else if (PlatformInfo.MAC) {
                String plist = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n"
                        + "<!DOCTYPE plist PUBLIC \"-//Apple//DTD PLIST 1.0//EN\" \"http://www.apple.com/DTDs/PropertyList-1.0.dtd\">\n"
                        + "<plist version=\"1.0\"><dict>\n"
                        + "  <key>Label</key><string>com.desktopstudiox.app</string>\n"
                        + "  <key>ProgramArguments</key><array><string>/bin/sh</string><string>-c</string><string>"
                        + escapeXml(cmd + " --tray") + "</string></array>\n"
                        + "  <key>RunAtLoad</key><true/>\n"
                        + "  <key>ProcessType</key><string>Interactive</string>\n"
                        + "</dict></plist>\n";
                Files.write(p, plist.getBytes(StandardCharsets.UTF_8));
                run("launchctl", "unload", p.toString());
                run("launchctl", "load", p.toString());
            } else if (PlatformInfo.LINUX) {
                String entry = "[Desktop Entry]\n"
                        + "Type=Application\n"
                        + "Name=DESKTOP STUDIO X\n"
                        + "Comment=Desktop customisation, metrics and theming\n"
                        + "Exec=" + cmd + " --tray\n"
                        + "Terminal=false\n"
                        + "X-GNOME-Autostart-enabled=true\n"
                        + "Categories=Utility;\n";
                Files.write(p, entry.getBytes(StandardCharsets.UTF_8));
            } else {
                return new Result(false, "This platform has no autostart mechanism the app can write to.", p);
            }
            if (!Files.isRegularFile(p) || Files.size(p) == 0) {
                return new Result(false, "The entry file did not survive the write.", p);
            }
            Log.info("autostart enabled: " + p + " -> " + cmd);
            return new Result(true, "Entry written: " + p + " (takes effect at the next sign-in)", p);
        } catch (Exception e) {
            Log.error("autostart enable failed", e);
            return new Result(false, "Could not write the entry: " + e.getMessage(), p);
        }
    }

    public static Result disable() {
        Path p = entryPath();
        try {
            boolean removed = Files.deleteIfExists(p);
            if (PlatformInfo.MAC) run("launchctl", "unload", p.toString());
            Log.info("autostart disabled: removed=" + removed + " path=" + p);
            return new Result(true, removed ? "Entry removed: " + p : "There was no entry to remove at " + p, p);
        } catch (Exception e) {
            Log.error("autostart disable failed", e);
            return new Result(false, "Could not remove the entry: " + e.getMessage(), p);
        }
    }

    /** Reads the entry back as text, so the settings page can show what will actually run. */
    public static String describe() {
        Path p = entryPath();
        if (!Files.isRegularFile(p)) return "Not set. Nothing runs at sign-in.";
        try {
            String text = new String(Files.readAllBytes(p), StandardCharsets.UTF_8).trim();
            return method() + " at " + p + System.lineSeparator() + text;
        } catch (Exception e) {
            return method() + " at " + p + " (unreadable: " + e.getMessage() + ")";
        }
    }

    private static void run(String... cmd) {
        try {
            new ProcessBuilder(cmd).redirectErrorStream(true).start().waitFor();
        } catch (Exception e) {
            Log.warn("autostart helper command failed: " + String.join(" ", cmd) + " - " + e.getMessage());
        }
    }

    private static String escapeXml(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
    }
}
