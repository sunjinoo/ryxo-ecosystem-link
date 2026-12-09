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
                root = Paths.get(appData == null ? System.getProperty("user.home") : appData, "Ryxo");
            } else if (os.contains("mac")) {
                root = Paths.get(System.getProperty("user.home"), "Library", "Application Support", "Ryxo");
            } else {
                String xdg = System.getenv("XDG_CONFIG_HOME");
                root = Paths.get(xdg == null ? System.getProperty("user.home") + "/.config" : xdg, "ryxo");
            }
        }
        try { Files.createDirectories(root); } catch (Exception ignored) { }
        return root;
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
     * The edition as it is written on screen: Lite, Max, Infinity. The window title uses it so that a Lite install
     * says Lite: the title used to say "Infinity Edition" in every edition, which is the one place the product's
     * own identity was wrong.
     */
    public static String editionLabel() {
        String e = edition();
        if ("lite".equals(e)) return "Lite";
        if ("max".equals(e)) return "Max";
        return "Infinity";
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
