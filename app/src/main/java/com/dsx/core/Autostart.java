package com.dsx.core;

import com.dsx.platform.PlatformAdapter;
import com.dsx.platform.Platforms;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Start-with-the-system, done per OS with the mechanism that OS actually reads. The mechanism itself
 * lives in the platform adapter:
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

    public static String method() { return Platforms.current().autostartMethod(); }

    public static Path entryPath() { return Platforms.current().autostartEntry(); }

    public static boolean enabled() {
        Path p = entryPath();
        return p != null && Files.isRegularFile(p);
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
        String cmd = launchCommand();
        PlatformAdapter.Result r = Platforms.current().enableAutostart(cmd);
        if (r.ok) Log.info("autostart enabled: " + r.path + " -> " + cmd);
        return new Result(r.ok, r.message, r.path);
    }

    public static Result disable() {
        PlatformAdapter.Result r = Platforms.current().disableAutostart();
        if (r.ok) Log.info("autostart disabled: " + r.message);
        return new Result(r.ok, r.message, r.path);
    }

    /** Reads the entry back as text, so the settings page can show what will actually run. */
    public static String describe() {
        Path p = entryPath();
        if (p == null) return "This platform has no autostart mechanism the app can write to.";
        if (!Files.isRegularFile(p)) return "Not set. Nothing runs at sign-in.";
        try {
            String text = new String(Files.readAllBytes(p), StandardCharsets.UTF_8).trim();
            return method() + " at " + p + System.lineSeparator() + text;
        } catch (Exception e) {
            return method() + " at " + p + " (unreadable: " + e.getMessage() + ")";
        }
    }
}
