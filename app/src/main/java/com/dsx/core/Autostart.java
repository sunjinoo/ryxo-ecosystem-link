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
 *   Windows  a value under HKCU\Software\Microsoft\Windows\CurrentVersion\Run (the per-user Run key), and the old
 *            Startup-folder .cmd is deleted when one is found, so switching start-with-the-system off really switches it
 *            off: a file in the Startup folder would start the app again whatever the key said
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

    /**
     * Swaps the adapter for a stand-in, for the tests only. A shipped build refuses: the adapter is chosen from the real
     * operating system and nothing outside this class may point it somewhere else.
     */
    public static void useAdapterForTest(PlatformAdapter a) {
        if (!BuildFlags.TEST_BUILD) throw new IllegalStateException("the autostart adapter can only be swapped in a test build");
        adapter = a;
    }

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
        String explicit = com.dsx.core.BuildFlags.testProperty("dsx.launchCommand", null);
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
        // No launcher anywhere. Build a command that starts the app from facts this process can check, and never
        // copy this process's command line: on Windows that is javaw.exe with the app's arguments and none of the
        // classpath, which fails in the JVM Launcher dialog before the app reaches its own code.
        return built(extraFlags);
    }

    /** The main class the packaged jar declares. */
    public static final String MAIN_CLASS = "com.dsx.ui.Main";

    /**
     * The login command built from this runtime and this classpath, for an install that ships no launcher.
     * The java comes from java.home, so it starts the app wherever that is; the classpath is the folder holding the
     * app's own jar when this is a packaged install, so it does not depend on how the app happened to be started.
     */
    public static String built(String extraFlags) {
        boolean windows = System.getProperty("os.name", "").toLowerCase(java.util.Locale.ROOT).contains("win");
        String javaHome = System.getProperty("java.home", "");
        String exe = javaHome == null || javaHome.isBlank()
                ? (windows ? "javaw.exe" : "java")
                : java.nio.file.Paths.get(javaHome, "bin", windows ? "javaw.exe" : "java").toString();
        StringBuilder sb = new StringBuilder(quoteIfNeeded(exe));
        String cp = classpath();
        if (cp != null && !cp.isBlank()) sb.append(" -cp ").append(quoteIfNeeded(cp));
        sb.append(' ').append(MAIN_CLASS).append(" --tray");
        if (extraFlags != null && !extraFlags.isBlank()) sb.append(' ').append(extraFlags.trim());
        return sb.toString();
    }

    /** {@code <install>/lib/*} when this runs from a packaged jar, else the classpath this process was loaded with. */
    static String classpath() {
        java.nio.file.Path lib = libDir();
        if (lib != null) return lib.toString() + java.io.File.separator + "*";
        return System.getProperty("java.class.path", "");
    }

    /** The folder holding this app's own jar, when that folder is the lib folder of a packaged install. */
    static java.nio.file.Path libDir() {
        try {
            java.security.CodeSource cs = Autostart.class.getProtectionDomain().getCodeSource();
            if (cs == null || cs.getLocation() == null) return null;
            java.nio.file.Path p = java.nio.file.Paths.get(cs.getLocation().toURI());
            java.nio.file.Path dir = java.nio.file.Files.isDirectory(p) ? p : p.getParent();
            if (dir == null) return null;
            return java.nio.file.Files.isRegularFile(dir.resolve("ryxo.jar")) ? dir : null;
        } catch (Throwable ignored) {
            return null;
        }
    }

    /**
     * The launcher script this install ships, or null when this is not a packaged install.
     *
     * The package puts Ryxo.cmd beside the runtime folder, and the packaged runtime lives at
     * {@code <install>/runtime}, so the launcher is the parent of java.home. A portable copy keeps its own
     * Ryxo.cmd beside the data folder, and dsx.home names that folder.
     */
    public static java.nio.file.Path launcher() {
        java.nio.file.Path homeDir = com.dsx.core.AppPaths.portableRoot();
        String home = homeDir == null ? "" : homeDir.toString();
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
        // The install this process is actually running from: <install>/lib/ryxo.jar puts the launcher at <install>.
        // java.home can point anywhere, or nowhere inside the install, when the app was started with another java.
        java.nio.file.Path lib = libDir();
        if (lib != null) {
            java.nio.file.Path install = lib.getParent();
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
