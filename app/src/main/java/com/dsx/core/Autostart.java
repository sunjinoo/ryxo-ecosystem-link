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

    public static boolean enabled() { return Platforms.current().autostartEnabled(); }

    /** The command the OS should run at login. The launcher script can set dsx.launchCommand to make it exact. */
    public static String launchCommand() { return launchCommand(""); }

    /**
     * The login command with the flags this build should start with. Two flags are managed here rather than inherited
     * from however the app happened to be started: {@code --tray} so nothing opens in the user's face at sign-in, and
     * {@code --desktop-layer} when the desktop layer is switched on, so the desktop is already themed when the
     * desktop appears.
     */
    public static String launchCommand(String extraFlags) {
        String explicit = System.getProperty("dsx.launchCommand");
        if (explicit != null && !explicit.isBlank()) {
            return extraFlags == null || extraFlags.isBlank() ? explicit : explicit + " " + extraFlags.trim();
        }
        try {
            ProcessHandle.Info info = ProcessHandle.current().info();
            String cmd = info.command().orElse("");
            String[] argv = info.arguments().orElse(new String[0]);
            StringBuilder sb = new StringBuilder(quoteIfNeeded(cmd));
            for (String a : argv) {
                if (a.startsWith("--snapshot") || a.startsWith("--view=") || a.startsWith("--exit-after")) continue;
                // managed here, never copied from this launch
                if (a.equals("--tray") || a.equals("--desktop-layer")) continue;
                sb.append(' ').append(quoteIfNeeded(a));
            }
            sb.append(" --tray");
            if (extraFlags != null && !extraFlags.isBlank()) sb.append(' ').append(extraFlags.trim());
            return sb.toString();
        } catch (Throwable ignored) {
        }
        String fallback = quoteIfNeeded(System.getProperty("java.home") + "/bin/java") + " --tray";
        return extraFlags == null || extraFlags.isBlank() ? fallback : fallback + " " + extraFlags.trim();
    }

    private static String quoteIfNeeded(String s) {
        if (s == null) return "";
        return s.contains(" ") && !s.startsWith("\"") ? "\"" + s + "\"" : s;
    }

    public static Result enable() { return enable(""); }

    /**
     * Writes the entry with the flags the app should start with at sign-in. Windows keeps one mechanism, the per-user
     * Run key, so switching start-with-the-system off in the app really switches it off.
     */
    public static Result enable(String extraFlags) {
        String cmd = launchCommand(extraFlags);
        PlatformAdapter.Result r = Platforms.current().enableAutostart(cmd);
        if (r.ok) Log.info("autostart enabled: " + r.message + " -> " + cmd);
        return new Result(r.ok, r.message, r.path);
    }

    public static Result disable() {
        PlatformAdapter.Result r = Platforms.current().disableAutostart();
        if (r.ok) Log.info("autostart disabled: " + r.message);
        return new Result(r.ok, r.message, r.path);
    }

    /** Reads the entry back as text, so the settings page can show what will actually run. */
    public static String describe() { return Platforms.current().autostartDescribe(); }
}
