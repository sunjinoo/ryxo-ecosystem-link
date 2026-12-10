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

    /** The key that records the user's choice, once the platform has actually written what it says it wrote. */
    public static final String KEY_CHOSEN = "ui.autostartChosen";

    /**
     * The adapter in use. A test swaps it for a stand-in so the decision below can be exercised without a registry.
     * The application never swaps it: the adapter is chosen once from the real operating system.
     */
    private static PlatformAdapter adapter = Platforms.current();

    static void useAdapterForTest(PlatformAdapter a) { adapter = a; }

    private Autostart() { }

    public static String method() { return adapter.autostartMethod(); }

    public static Path entryPath() { return adapter.autostartEntry(); }

    public static boolean enabled() { return adapter.autostartEnabled(); }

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
        // The launcher the package ships is the one form measured to start the app, so it is the one written into the
        // entry. The command line of this process is not: it is whatever started us, and on Windows that is
        // javaw.exe with the app's arguments but none of the classpath the launcher sets, which fails before the app
        // reaches its own code. Standardising on the launcher is the fix; a raw javaw command is never written here.
        java.nio.file.Path launcher = launcher();
        if (launcher != null) {
            // Quoted the way the installer writes it, so a user name or folder with a space cannot split the command.
            StringBuilder sb = new StringBuilder("\"").append(launcher.toAbsolutePath()).append("\"");
            sb.append(" --tray");
            if (extraFlags != null && !extraFlags.isBlank()) sb.append(' ').append(extraFlags.trim());
            return sb.toString();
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

    /**
     * The launcher script this install ships, or null when this is not a packaged install.
     *
     * The package puts Ryxo.cmd beside the runtime folder, and the packaged runtime lives at
     * {@code <install>/runtime}, so the launcher is the parent of java.home. A portable copy keeps its own
     * Ryxo.cmd beside the data folder, and dsx.home names that folder.
     */
    public static java.nio.file.Path launcher() {
        String home = System.getProperty("dsx.home", "");
        if (home != null && !home.isBlank()) {
            java.nio.file.Path p = java.nio.file.Paths.get(home, "Ryxo.cmd");
            if (java.nio.file.Files.isRegularFile(p)) return p;
        }
        String javaHome = System.getProperty("java.home", "");
        if (javaHome != null && !javaHome.isBlank()) {
            java.nio.file.Path install = java.nio.file.Paths.get(javaHome).getParent();
            if (install != null) {
                java.nio.file.Path p = install.resolve("Ryxo.cmd");
                if (java.nio.file.Files.isRegularFile(p)) return p;
            }
        }
        return null;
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
        PlatformAdapter.Result r = adapter.enableAutostart(cmd);
        if (r.ok) Log.info("autostart enabled: " + r.message + " -> " + cmd);
        return new Result(r.ok, r.message, r.path);
    }

    public static Result disable() {
        PlatformAdapter.Result r = adapter.disableAutostart();
        if (r.ok) Log.info("autostart disabled: " + r.message);
        return new Result(r.ok, r.message, r.path);
    }

    /** Reads the entry back as text, so the settings page can show what will actually run. */
    public static String describe() { return adapter.autostartDescribe(); }

    /**
     * The first-run default: start with the system, written once.
     *
     * The choice is recorded only when the platform reported that it really wrote the entry and read it back. A write
     * that fails leaves the choice unmade, so the next start tries again; the earlier code saved the choice whatever
     * happened, which turned one failed write into a permanent, silent no.
     *
     * @return true when this call recorded the choice
     */
    public static boolean chooseOnFirstRun(Settings settings, boolean layerOn) {
        if (settings.getBool(KEY_CHOSEN, false)) return false;
        if (!enabled()) {
            Result r = enable(layerOn ? "--desktop-layer" : "");
            if (!r.ok) {
                Log.error("autostart enable failed on the first run, so the choice is left unmade and the next start "
                        + "will try again: " + r.message, null);
                return false;
            }
            Log.info("autostart enabled by default: " + r.message + " -> " + r.path);
        }
        settings.set(KEY_CHOSEN, true);
        settings.save();
        return true;
    }
}
