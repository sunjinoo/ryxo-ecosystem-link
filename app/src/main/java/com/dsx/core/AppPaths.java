package com.dsx.core;

import java.nio.file.*;

/** Where the app keeps its data, per OS. Portable mode wins if a "data" folder sits next to the app. */
public final class AppPaths {
    private static Path root;
    private static Path portableRoot;

    private AppPaths() { }

    /** {@code --data=DIR}: portable mode, stated by the process itself and not readable from the environment. */
    public static synchronized void setPortableRoot(Path dir) {
        portableRoot = dir;
        root = null;
    }

    /** The portable root this process was started with, or null. */
    public static synchronized Path portableRoot() {
        return portableRoot;
    }

    /**
     * The data root, computed and not created.
     *
     * <p>Asking where something might be is not a reason to make a directory: a search for a build record, a log file
     * probe or a checker deciding where to look used to leave an empty data folder behind on a machine that had never
     * run the app. Callers that are about to write use {@link #root()}, which creates it.
     */
    public static synchronized Path rootPath() {
        if (root != null) return root;
        // dsx.home is a test hook and only a test build reads it; a shipped package decides from --data, which only
        // this process can set, and from the platform's own folder. The data root holds the settings, the logs, the
        // vault, the pair record and the audit trail, so nothing outside the process may choose it.
        String testHome = BuildFlags.testProperty("dsx.home", "");
        Path stated = portableRoot != null ? portableRoot : (testHome.isBlank() ? null : Paths.get(testHome));
        Path portable = stated == null ? null : stated.resolve("data");
        if (portable != null && (Files.isDirectory(portable) || stated != null)) {
            root = portable.toAbsolutePath();
        } else {
            String os = System.getProperty("os.name", "").toLowerCase();
            if (os.contains("win")) {
                String appData = System.getenv("APPDATA");
                root = Paths.get(appData == null ? System.getProperty("user.home") : appData, "Ryxo");
            } else if (os.contains("mac")) {
                root = Paths.get(System.getProperty("user.home"), "Library", "Application Support", "Ryxo");
            } else {
                String xdg = System.getenv("XDG_CONFIG_HOME");
                root = Paths.get(xdg == null ? System.getProperty("user.home") + "/.config" : xdg, "ryxo");
            }
        }
        return root;
    }

    /** The data root, created. Everything that writes goes through here; everything that only looks uses rootPath(). */
    public static synchronized Path root() {
        Path computed = rootPath();
        try { Files.createDirectories(computed); } catch (Exception ignored) { }
        return computed;
    }

    public static Path logs() { return root().resolve("logs"); }
    public static Path themes() { return root().resolve("themes"); }
    public static Path backups() { return root().resolve("backups"); }
    public static Path plugins() { return root().resolve("plugins"); }
    /**
     * The edition this build carries, read from the stamp the packaging script bakes into the jar. A build with no
     * stamp is the master build.
     */
    public static String edition() {
        try (java.io.InputStream in = AppPaths.class.getResourceAsStream("/edition.txt")) {
            if (in != null) {
                String baked = new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8).trim();
                if (!baked.isEmpty()) return baked;
            }
        } catch (Exception ignored) {
            // no stamp, or a jar built by hand: the master edition is the safe answer
        }
        return "infinity";
    }

    /**
     * Settings are per edition. Lite, Max and Infinity are different products on the same machine, so they must not
     * share a last page, a theme, a window geometry or a widget layout: one edition's state is not another's to read.
     */
    public static Path settingsFile() { return root().resolve("settings-" + edition() + ".json"); }

    /** Window effects are per edition for the same reason settings are: they are this product's own appearance. */
    public static Path windowEffectsFile() { return root().resolve("window-effects-" + edition() + ".json"); }
    public static Path runtimeDir() { return root().resolve("runtime"); }
}
